import React from 'react';

export default function HomePage() {
  const endpoints = [
    {
      path: '/api/health',
      desc: 'Backend status & CoinGecko API tier check (no secrets exposed)',
    },
    {
      path: '/api/market/pulse?vs=usd,vnd,eur,sgd',
      desc: 'Multi-fiat CoinGecko /simple/price + Solana trending long-tail pools',
    },
    {
      path: '/api/pos/quote?fiat=USD&amount=4.50&payMint=DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263',
      desc: 'Merchant Tap-to-Pay fiat-to-SPL quote & DEX liquidity depth',
    },
    {
      path: '/api/token/inspect?address=DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263',
      desc: 'CoinGecko Onchain security, top pools, 24h OHLCV sparkline & Solana RPC authority check',
    },
    {
      path: '/api/wallet/overview?address=Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU',
      desc: 'Solana Devnet/Mainnet holdings + CoinGecko multi-token valuation + SGT/$SKR perks',
    },
    {
      path: '/.well-known/assetlinks.json',
      desc: 'Android Digital Asset Links for com.seekertap.solana Seeker Connect MWA identity',
    },
  ];

  return (
    <main style={{ maxWidth: 880, margin: '0 auto', padding: '48px 24px' }}>
      <div
        style={{
          display: 'inline-block',
          padding: '4px 12px',
          borderRadius: 999,
          background: 'rgba(20, 241, 149, 0.14)',
          color: '#14F195',
          fontSize: 12,
          fontWeight: 700,
          letterSpacing: '0.06em',
        }}
      >
        SEEKERTAP ANDROID PROXY · POWERED BY COINGECKO API
      </div>
      <h1 style={{ fontSize: 34, marginTop: 14, marginBottom: 10 }}>
        SeekerTap — CoinGecko &amp; Solana Mobile Backend
      </h1>
      <p style={{ color: '#9CB3AA', lineHeight: 1.6, marginBottom: 28 }}>
        Keeps <code style={{ color: '#8CE63C' }}>COINGECKO_API_KEY</code> off the Android APK
        while powering real-time fiat-to-SPL Tap &amp; Pay quotes, long-tail token X-Ray safety
        checks, 24h OHLCV sparklines, and Seeker Genesis Token perks.
      </p>

      <div style={{ display: 'grid', gap: 12 }}>
        {endpoints.map((ep) => (
          <a
            key={ep.path}
            href={ep.path}
            style={{
              display: 'block',
              padding: '16px 18px',
              borderRadius: 12,
              background: '#0F171B',
              border: '1px solid #1E3239',
              textDecoration: 'none',
              color: 'inherit',
            }}
          >
            <div style={{ color: '#14F195', fontFamily: 'monospace', fontSize: 14 }}>
              GET {ep.path}
            </div>
            <div style={{ color: '#9CB3AA', fontSize: 13, marginTop: 4 }}>{ep.desc}</div>
          </a>
        ))}
      </div>
    </main>
  );
}
