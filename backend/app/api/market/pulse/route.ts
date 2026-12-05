import { NextRequest, NextResponse } from 'next/server';
import {
  getMultiOnchainTokens,
  getSimpleFiatPrices,
  getTrendingSolanaPools,
  KNOWN_SOLANA_TOKENS,
} from '@/lib/coingecko';

export const dynamic = 'force-dynamic';

interface GenericOnchainItem {
  id?: string;
  attributes?: Record<string, unknown>;
  relationships?: {
    base_token?: { data?: { id?: string } };
    dex?: { data?: { id?: string } };
  };
}

export async function GET(req: NextRequest) {
  try {
    const vsParam = req.nextUrl.searchParams.get('vs') || 'usd,vnd,eur,sgd,brl';
    const vsCurrencies = vsParam
      .split(',')
      .map((s) => s.trim().toLowerCase())
      .filter(Boolean);

    const [simple, trending, multi] = await Promise.all([
      getSimpleFiatPrices(
        KNOWN_SOLANA_TOKENS.map((t) => t.coingeckoId),
        vsCurrencies,
      ),
      getTrendingSolanaPools(),
      getMultiOnchainTokens(KNOWN_SOLANA_TOKENS.map((t) => t.mint)),
    ]);

    const trendingData = (trending.json?.data as GenericOnchainItem[] | undefined) ?? [];
    const includedTokens = (trending.json?.included as GenericOnchainItem[] | undefined) ?? [];
    const tokenLookup = new Map(includedTokens.map((i) => [i.id, i.attributes || {}]));

    const trendingPools = trendingData.slice(0, 8).map((pool) => {
      const a = pool.attributes || {};
      const baseId = pool.relationships?.base_token?.data?.id || '';
      const baseMint = baseId.startsWith('solana_') ? baseId.slice('solana_'.length) : '';
      const baseMeta = tokenLookup.get(baseId);
      const changeMap = (a.price_change_percentage as Record<string, string> | undefined) || {};
      const volMap = (a.volume_usd as Record<string, string> | undefined) || {};

      return {
        poolAddress: String(a.address || ''),
        name: String(a.name || 'Solana Pool'),
        baseMint,
        baseSymbol: String(baseMeta?.symbol || String(a.name || '').split('/')[0] || 'SPL').trim(),
        priceUsd: Number(a.base_token_price_usd || 0),
        change24hPct: Number(changeMap.h24 || 0),
        reserveUsd: Number(a.reserve_in_usd || 0),
        volume24hUsd: Number(volMap.h24 || 0),
        dex: String(pool.relationships?.dex?.data?.id || 'raydium'),
      };
    });

    const multiData = (multi?.data as GenericOnchainItem[] | undefined) ?? [];
    const onchainPriceByMint = new Map<string, number>();
    for (const item of multiData) {
      const attrs = item.attributes || {};
      const addr = String(attrs.address || '');
      const p = Number(attrs.price_usd || 0);
      if (addr && p > 0) onchainPriceByMint.set(addr.toLowerCase(), p);
    }

    const coreTokens = KNOWN_SOLANA_TOKENS.map((t) => {
      const row = simple.data[t.coingeckoId] || {};
      const usdPrice =
        typeof row.usd === 'number' && row.usd > 0
          ? row.usd
          : onchainPriceByMint.get(t.mint.toLowerCase()) || 0;
      const change24h = typeof row.usd_24h_change === 'number' ? row.usd_24h_change : 0;

      return {
        symbol: t.symbol,
        name: t.name,
        mint: t.mint,
        decimals: t.decimals,
        coingeckoId: t.coingeckoId,
        priceUsd: usdPrice,
        change24hPct: Number(change24h.toFixed(2)),
        fiatPrices: row,
      };
    });

    return NextResponse.json({
      ok: true,
      source: simple.source,
      attribution: 'Powered by CoinGecko API',
      coreTokens,
      trendingPools,
      updatedAt: new Date().toISOString(),
    });
  } catch (err: unknown) {
    const message = err instanceof Error ? err.message : 'Failed to fetch market pulse';
    return NextResponse.json({ ok: false, error: message }, { status: 500 });
  }
}
