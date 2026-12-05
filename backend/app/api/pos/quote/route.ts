import { NextRequest, NextResponse } from 'next/server';
import {
  deriveFiatPerUsd,
  getOnchainTokenWithPools,
  getSimpleFiatPrices,
  KNOWN_SOLANA_TOKENS,
  type FiatCode,
} from '@/lib/coingecko';

export const dynamic = 'force-dynamic';

const ALLOWED_FIAT = new Set<FiatCode>(['USD', 'VND', 'EUR', 'SGD', 'BRL']);

export async function GET(req: NextRequest) {
  try {
    const rawFiat = (req.nextUrl.searchParams.get('fiat') || 'USD').toUpperCase() as FiatCode;
    const fiat: FiatCode = ALLOWED_FIAT.has(rawFiat) ? rawFiat : 'USD';
    const rawAmount = Number(req.nextUrl.searchParams.get('amount') || '4.5');
    const amountFiat = Number.isFinite(rawAmount) && rawAmount > 0 ? rawAmount : 4.5;
    const payMint =
      req.nextUrl.searchParams.get('payMint')?.trim() || KNOWN_SOLANA_TOKENS[2].mint; // BONK default long-tail demo

    const known = KNOWN_SOLANA_TOKENS.find(
      (t) => t.mint.toLowerCase() === payMint.toLowerCase(),
    );

    const [simple, onchain] = await Promise.all([
      getSimpleFiatPrices(
        ['solana', 'usd-coin', ...(known ? [known.coingeckoId] : [])],
        ['usd', 'vnd', 'eur', 'sgd', 'brl'],
      ),
      getOnchainTokenWithPools(payMint),
    ]);

    const fiatPerUsd = deriveFiatPerUsd(simple.data, fiat);
    const amountUsd = amountFiat / fiatPerUsd;

    const attrs = (onchain.json?.data as { attributes?: Record<string, unknown> } | undefined)
      ?.attributes;
    const included =
      (onchain.json?.included as Array<{ attributes?: Record<string, unknown> }> | undefined) ?? [];

    const onchainUsd = Number(attrs?.price_usd || 0);
    const simpleUsd = known ? Number(simple.data[known.coingeckoId]?.usd || 0) : 0;
    const tokenPriceUsd = onchainUsd > 0 ? onchainUsd : simpleUsd;

    if (tokenPriceUsd <= 0) {
      return NextResponse.json(
        { ok: false, error: 'Unable to resolve CoinGecko price for payMint' },
        { status: 404 },
      );
    }

    const topPool = included[0]?.attributes || {};
    const topPoolLiquidityUsd = Number(
      topPool.reserve_in_usd || attrs?.total_reserve_in_usd || 0,
    );
    const symbol = String(attrs?.symbol || known?.symbol || 'SPL');
    const name = String(attrs?.name || known?.name || 'Solana Token');
    const tokenAmountExact = amountUsd / tokenPriceUsd;
    const decimals = Number(attrs?.decimals ?? known?.decimals ?? 6);

    return NextResponse.json({
      ok: true,
      source: onchain.source,
      attribution: 'Powered by CoinGecko API',
      quote: {
        fiatCurrency: fiat,
        fiatAmount: Number(amountFiat.toFixed(2)),
        fiatPerUsd: Number(fiatPerUsd.toFixed(4)),
        usdEquivalent: Number(amountUsd.toFixed(4)),
        payMint,
        symbol,
        name,
        decimals,
        tokenPriceUsd,
        tokenAmount: Number(tokenAmountExact.toFixed(tokenAmountExact >= 100 ? 2 : 6)),
        topPoolName: String(topPool.name || `${symbol} / SOL`),
        topPoolLiquidityUsd: Number(topPoolLiquidityUsd.toFixed(2)),
        liquidityWarning: topPoolLiquidityUsd > 0 && topPoolLiquidityUsd < 25000,
        seekerSgtFeePct: 0,
        timestamp: new Date().toISOString(),
      },
    });
  } catch (err: unknown) {
    const message = err instanceof Error ? err.message : 'POS quote error';
    return NextResponse.json({ ok: false, error: message }, { status: 500 });
  }
}
