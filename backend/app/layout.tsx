import type { Metadata } from 'next';
import React from 'react';

export const metadata: Metadata = {
  title: 'SeekerTap API Proxy | CoinGecko + Solana Mobile Seeker',
  description:
    'Keyless-to-APK CoinGecko API proxy and Solana RPC security verifier for the SeekerTap Android mobile app.',
};

export default function RootLayout({
  children,
}: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en">
      <body
        style={{
          margin: 0,
          backgroundColor: '#080D10',
          color: '#E7EFEA',
          fontFamily: 'system-ui, -apple-system, sans-serif',
        }}
      >
        {children}
      </body>
    </html>
  );
}
