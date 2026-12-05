import { NextRequest, NextResponse } from 'next/server';
import {
  getMultiOnchainTokens,
  getSimpleFiatPrices,
  KNOWN_SOLANA_TOKENS,
} from '@/lib/coingecko';
import { fetchWalletBalancesAndHoldings } from '@/lib/solana';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    const address =
      req.nextUrl.searchParams.get('address')?.trim() ||
      'Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU';

    const [rpcState, simple] = await Promise.all([
      fetchWalletBalancesAndHoldings(address),
      getSimpleFiatPrices(['solana', 'usd-coin'], ['usd']),
    ]);

    const solPriceUsd = Number(simple.data.solana?.usd || 0);
    const mints = rpcState.holdings.map((h) => h.mint);
    const multi = await getMultiOnchainTokens(mints);
    const multiList =
      (multi?.data as Array<{ attributes?: Record<string, unknown> }> | undefined) ?? [];

    const byMint = new Map<
      string,
      { symbol: string; name: string; priceUsd: number }
    >();
    for (const item of multiList) {
      const a = item.attributes || {};
      const addr = String(a.address || '');
      if (addr) {
        byMint.set(addr.toLowerCase(), {
          symbol: String(a.symbol || 'SPL'),
          name: String(a.name || 'Solana Token'),
          priceUsd: Number(a.price_usd || 0),
        });
      }
    }

    const enrichedHoldings = rpcState.holdings.map((h) => {
      const meta = byMint.get(h.mint.toLowerCase());
      const known = KNOWN_SOLANA_TOKENS.find(
        (k) => k.mint.toLowerCase() === h.mint.toLowerCase(),
      );
      const priceUsd = meta?.priceUsd || 0;
      return {
        mint: h.mint,
        symbol: meta?.symbol || known?.symbol || `${h.mint.slice(0, 4)}…`,
        name: meta?.name || known?.name || 'SPL Token',
        uiAmount: h.uiAmount,
        priceUsd,
        valueUsd: Number((h.uiAmount * priceUsd).toFixed(2)),
      };
    });

    const solValueUsd = Number((rpcState.mainnetSol * solPriceUsd).toFixed(2));
    const totalPortfolioUsd = Number(
      (
        solValueUsd +
        enrichedHoldings.reduce((acc, item) => acc + item.valueUsd, 0)
      ).toFixed(2),
    );

    const hasSeekerGenesisToken = enrichedHoldings.some(
      (h) =>
        h.symbol.toUpperCase() === 'SGT' ||
        h.name.toLowerCase().includes('seeker genesis'),
    );
    const hasSkr = enrichedHoldings.some((h) => h.symbol.toUpperCase() === 'SKR');

    return NextResponse.json({
      ok: true,
      source: simple.source,
      attribution: 'Powered by CoinGecko API',
      wallet: {
        address,
        devnetSol: rpcState.devnetSol,
        mainnetSol: rpcState.mainnetSol,
        solPriceUsd,
        totalPortfolioUsd,
        seekerPerks: {
          hasSeekerGenesisToken,
          hasSkr,
          posFeePct: 0,
          tierLabel: hasSeekerGenesisToken
            ? 'Seeker Genesis Verified · 0% Fee'
            : 'Seeker Preview Mode · 0% Hackathon Fee',
        },
        holdings: enrichedHoldings,
      },
    });
  } catch (err: unknown) {
    const message = err instanceof Error ? err.message : 'Wallet overview failed';
    return NextResponse.json({ ok: false, error: message }, { status: 500 });
  }
}
