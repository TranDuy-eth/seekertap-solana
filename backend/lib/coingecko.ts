export const KNOWN_SOLANA_TOKENS = [
  {
    symbol: 'SOL',
    name: 'Wrapped SOL',
    coingeckoId: 'solana',
    mint: 'So11111111111111111111111111111111111111112',
    decimals: 9,
  },
  {
    symbol: 'USDC',
    name: 'USD Coin',
    coingeckoId: 'usd-coin',
    mint: 'EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v',
    decimals: 6,
  },
  {
    symbol: 'BONK',
    name: 'Bonk',
    coingeckoId: 'bonk',
    mint: 'DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263',
    decimals: 5,
  },
  {
    symbol: 'JUP',
    name: 'Jupiter',
    coingeckoId: 'jupiter-exchange-solana',
    mint: 'JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN',
    decimals: 6,
  },
  {
    symbol: 'WIF',
    name: 'dogwifhat',
    coingeckoId: 'dogwifcoin',
    mint: 'EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm',
    decimals: 6,
  },
  {
    symbol: 'PENGU',
    name: 'Pudgy Penguins',
    coingeckoId: 'pudgy-penguins',
    mint: '2zMMhcVQEXDtdE6vsFS7S7D5oUodfJHE8vd1gnBouauv',
    decimals: 6,
  },
] as const;

export type FiatCode = 'USD' | 'VND' | 'EUR' | 'SGD' | 'BRL';

const FIAT_FX_FALLBACK: Record<FiatCode, number> = {
  USD: 1,
  VND: 25400,
  EUR: 0.92,
  SGD: 1.34,
  BRL: 5.8,
};

function getCgCoreConfig(): {
  coreBase: string;
  onchainBase: string;
  headers: Record<string, string>;
  tierLabel: string;
} {
  const apiKey = process.env.COINGECKO_API_KEY?.trim();
  const tier = (process.env.COINGECKO_API_TIER || 'pro').toLowerCase();

  if (apiKey && tier === 'pro') {
    return {
      coreBase: 'https://pro-api.coingecko.com/api/v3',
      onchainBase: 'https://pro-api.coingecko.com/api/v3/onchain',
      headers: { accept: 'application/json', 'x-cg-pro-api-key': apiKey },
      tierLabel: 'CoinGecko Analyst/Pro API',
    };
  }
  if (apiKey && tier === 'demo') {
    return {
      coreBase: 'https://api.coingecko.com/api/v3',
      onchainBase: 'https://api.coingecko.com/api/v3/onchain',
      headers: { accept: 'application/json', 'x-cg-demo-api-key': apiKey },
      tierLabel: 'CoinGecko Demo API',
    };
  }
  return {
    coreBase: 'https://api.coingecko.com/api/v3',
    onchainBase: 'https://api.geckoterminal.com/api/v2',
    headers: { accept: 'application/json' },
    tierLabel: 'CoinGecko Public + Onchain API',
  };
}

export async function fetchCgJson<T>(url: string, headers: Record<string, string>): Promise<T | null> {
  try {
    const res = await fetch(url, {
      headers,
      next: { revalidate: 20 },
      signal: AbortSignal.timeout(7000),
    });
    if (!res.ok) return null;
    return (await res.json()) as T;
  } catch {
    return null;
  }
}

export async function getSimpleFiatPrices(
  coinIds: string[] = ['solana', 'usd-coin', 'bonk', 'jupiter-exchange-solana', 'dogwifcoin', 'pudgy-penguins'],
  vsCurrencies: string[] = ['usd', 'vnd', 'eur', 'sgd', 'brl'],
) {
  const cfg = getCgCoreConfig();
  const params = new URLSearchParams({
    ids: coinIds.join(','),
    vs_currencies: vsCurrencies.join(','),
    include_24hr_change: 'true',
  });

  const primary = await fetchCgJson<Record<string, Record<string, number>>>(
    `${cfg.coreBase}/simple/price?${params.toString()}`,
    cfg.headers,
  );
  if (primary) {
    return { data: primary, source: cfg.tierLabel };
  }

  const fallback = await fetchCgJson<Record<string, Record<string, number>>>(
    `https://api.coingecko.com/api/v3/simple/price?${params.toString()}`,
    { accept: 'application/json' },
  );
  return {
    data: fallback ?? {},
    source: fallback ? 'CoinGecko Public API' : 'CoinGecko Onchain Fallback',
  };
}

export async function getOnchainTokenWithPools(mint: string) {
  const cfg = getCgCoreConfig();
  const path = `/networks/solana/tokens/${encodeURIComponent(mint)}?include=top_pools`;
  const primary = await fetchCgJson<Record<string, unknown>>(
    `${cfg.onchainBase}${path}`,
    cfg.headers,
  );
  if (primary) return { json: primary, source: cfg.tierLabel };

  const pub = await fetchCgJson<Record<string, unknown>>(
    `https://api.geckoterminal.com/api/v2${path}`,
    { accept: 'application/json;version=20230302' },
  );
  return { json: pub, source: 'CoinGecko Onchain API' };
}

export async function getOnchainTokenInfo(mint: string) {
  const cfg = getCgCoreConfig();
  const path = `/networks/solana/tokens/${encodeURIComponent(mint)}/info`;
  const primary = await fetchCgJson<Record<string, unknown>>(
    `${cfg.onchainBase}${path}`,
    cfg.headers,
  );
  if (primary) return primary;

  return await fetchCgJson<Record<string, unknown>>(
    `https://api.geckoterminal.com/api/v2${path}`,
    { accept: 'application/json;version=20230302' },
  );
}

export async function getPoolOhlcv24h(poolAddress: string) {
  const cfg = getCgCoreConfig();
  const path = `/networks/solana/pools/${encodeURIComponent(poolAddress)}/ohlcv/hour?aggregate=1&limit=24`;
  const primary = await fetchCgJson<Record<string, unknown>>(
    `${cfg.onchainBase}${path}`,
    cfg.headers,
  );
  if (primary) return primary;

  return await fetchCgJson<Record<string, unknown>>(
    `https://api.geckoterminal.com/api/v2${path}`,
    { accept: 'application/json;version=20230302' },
  );
}

export async function getTrendingSolanaPools() {
  const cfg = getCgCoreConfig();
  const path = '/networks/solana/trending_pools?include=base_token&page=1';
  const primary = await fetchCgJson<Record<string, unknown>>(
    `${cfg.onchainBase}${path}`,
    cfg.headers,
  );
  if (primary) return { json: primary, source: cfg.tierLabel };

  const pub = await fetchCgJson<Record<string, unknown>>(
    `https://api.geckoterminal.com/api/v2${path}`,
    { accept: 'application/json;version=20230302' },
  );
  return { json: pub, source: 'CoinGecko Onchain API' };
}

export async function getMultiOnchainTokens(mints: string[]) {
  if (mints.length === 0) return null;
  const cfg = getCgCoreConfig();
  const joined = mints.slice(0, 20).map(encodeURIComponent).join(',');
  const path = `/networks/solana/tokens/multi/${joined}`;
  const primary = await fetchCgJson<Record<string, unknown>>(
    `${cfg.onchainBase}${path}`,
    cfg.headers,
  );
  if (primary) return primary;

  return await fetchCgJson<Record<string, unknown>>(
    `https://api.geckoterminal.com/api/v2${path}`,
    { accept: 'application/json;version=20230302' },
  );
}

export function deriveFiatPerUsd(
  simplePrices: Record<string, Record<string, number>>,
  fiat: FiatCode,
): number {
  if (fiat === 'USD') return 1;
  const key = fiat.toLowerCase();
  const usdc = simplePrices['usd-coin'];
  if (usdc && typeof usdc[key] === 'number' && typeof usdc.usd === 'number' && usdc.usd > 0) {
    return usdc[key] / usdc.usd;
  }
  const sol = simplePrices.solana;
  if (sol && typeof sol[key] === 'number' && typeof sol.usd === 'number' && sol.usd > 0) {
    return sol[key] / sol.usd;
  }
  return FIAT_FX_FALLBACK[fiat];
}
