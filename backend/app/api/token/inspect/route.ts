import { NextRequest, NextResponse } from 'next/server';
import {
  getOnchainTokenInfo,
  getOnchainTokenWithPools,
  getPoolOhlcv24h,
  KNOWN_SOLANA_TOKENS,
} from '@/lib/coingecko';
import { inspectSolanaMintAuthorities } from '@/lib/solana';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    const address =
      req.nextUrl.searchParams.get('address')?.trim() || KNOWN_SOLANA_TOKENS[2].mint;

    const [{ json: tokenJson, source }, infoJson, authorityAudit] = await Promise.all([
      getOnchainTokenWithPools(address),
      getOnchainTokenInfo(address),
      inspectSolanaMintAuthorities(address),
    ]);

    const tokenData = (tokenJson?.data as {
      attributes?: Record<string, unknown>;
      relationships?: { top_pools?: { data?: Array<{ id?: string }> } };
    }) || {};
    const attrs = tokenData.attributes || {};
    const includedPools =
      (tokenJson?.included as Array<{ attributes?: Record<string, unknown> }> | undefined) ?? [];
    const primaryPool = includedPools[0]?.attributes || {};
    const primaryPoolId = tokenData.relationships?.top_pools?.data?.[0]?.id || '';
    const primaryPoolAddress = primaryPoolId.startsWith('solana_')
      ? primaryPoolId.slice('solana_'.length)
      : String(primaryPool.address || '');

    let sparkline: number[] = [];
    if (primaryPoolAddress) {
      const ohlcv = await getPoolOhlcv24h(primaryPoolAddress);
      const list =
        ((ohlcv?.data as { attributes?: { ohlcv_list?: number[][] } } | undefined)?.attributes
          ?.ohlcv_list ?? []) as number[][];
      sparkline = list
        .slice()
        .reverse()
        .map((row) => Number(row[4] || 0))
        .filter((v) => v > 0);
    }

    const infoAttrs =
      (infoJson?.data as { attributes?: Record<string, unknown> } | undefined)?.attributes || {};
    const holders = (infoAttrs.holders as {
      count?: number;
      distribution_percentage?: { top_10?: string };
    }) || {};
    const gtScore =
      typeof infoAttrs.gt_score === 'number' ? Number(infoAttrs.gt_score.toFixed(1)) : null;

    const totalReserveUsd = Number(
      primaryPool.reserve_in_usd || attrs.total_reserve_in_usd || 0,
    );
    const priceChange =
      (primaryPool.price_change_percentage as Record<string, string> | undefined) || {};
    const txStats =
      (primaryPool.transactions as
        | Record<string, { buys?: number; sells?: number }>
        | undefined) || {};
    const h24Tx = txStats.h24 || {};
    const buys24h = Number(h24Tx.buys || 0);
    const sells24h = Number(h24Tx.sells || 0);
    const top10Pct = Number(holders.distribution_percentage?.top_10 || 0);

    let safetyScore = 50;
    if (authorityAudit?.isImmutableMint) safetyScore += 18;
    else if (authorityAudit && !authorityAudit.isImmutableMint) safetyScore -= 20;
    if (authorityAudit?.isFreezeDisabled) safetyScore += 15;
    else if (authorityAudit && !authorityAudit.isFreezeDisabled) safetyScore -= 20;
    if (totalReserveUsd >= 250000) safetyScore += 15;
    else if (totalReserveUsd >= 25000) safetyScore += 8;
    else if (totalReserveUsd > 0 && totalReserveUsd < 10000) safetyScore -= 25;
    if (top10Pct > 0 && top10Pct <= 35) safetyScore += 8;
    else if (top10Pct >= 70) safetyScore -= 15;
    if (gtScore !== null && gtScore >= 60) safetyScore += 6;
    safetyScore = Math.max(0, Math.min(100, safetyScore));

    const verdict =
      safetyScore >= 75 ? 'SAFE_TO_PAY' : safetyScore >= 45 ? 'CAUTION' : 'HIGH_RISK';

    return NextResponse.json({
      ok: true,
      source,
      attribution: 'Powered by CoinGecko API',
      token: {
        address,
        symbol: String(attrs.symbol || infoAttrs.symbol || 'SPL'),
        name: String(attrs.name || infoAttrs.name || 'Solana Token'),
        priceUsd: Number(attrs.price_usd || primaryPool.base_token_price_usd || 0),
        change24hPct: Number(priceChange.h24 || 0),
        volume24hUsd: Number(
          (attrs.volume_usd as { h24?: string } | undefined)?.h24 || 0,
        ),
        liquidityUsd: Number(totalReserveUsd.toFixed(2)),
        fdvUsd: Number(attrs.fdv_usd || 0),
        topPoolAddress: primaryPoolAddress,
        topPoolName: String(primaryPool.name || ''),
        buys24h,
        sells24h,
        holdersCount: Number(holders.count || 0),
        top10HolderPct: top10Pct,
        gtScore,
        safetyScore,
        verdict,
        authorityAudit,
        sparkline,
      },
    });
  } catch (err: unknown) {
    const message = err instanceof Error ? err.message : 'Token inspect error';
    return NextResponse.json({ ok: false, error: message }, { status: 500 });
  }
}
