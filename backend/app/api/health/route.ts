import { NextResponse } from 'next/server';

export const dynamic = 'force-dynamic';

export async function GET() {
  const hasKey = Boolean(process.env.COINGECKO_API_KEY?.trim());
  const tier = (process.env.COINGECKO_API_TIER || (hasKey ? 'pro' : 'public')).toLowerCase();

  return NextResponse.json({
    ok: true,
    service: 'SeekerTap Mobile Proxy',
    appId: 'com.seekertap.solana',
    coingeckoConfigured: hasKey,
    tier,
    attribution: 'Powered by CoinGecko API',
    timestamp: new Date().toISOString(),
  });
}
