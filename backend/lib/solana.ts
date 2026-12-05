export interface MintAuthorityAudit {
  mint: string;
  program: string;
  mintAuthority: string | null;
  freezeAuthority: string | null;
  isImmutableMint: boolean;
  isFreezeDisabled: boolean;
  token2022RiskFlags: string[];
}

export interface RpcHolding {
  mint: string;
  uiAmount: number;
  decimals: number;
}

const MAINNET_RPCS = [
  process.env.SOLANA_MAINNET_RPC_URL || 'https://api.mainnet-beta.solana.com',
  'https://solana-rpc.publicnode.com',
];

const DEVNET_RPCS = [
  process.env.SOLANA_DEVNET_RPC_URL || 'https://api.devnet.solana.com',
];

async function rpcRequest<T>(
  urls: string[],
  method: string,
  params: unknown[],
): Promise<T | null> {
  for (const url of urls) {
    try {
      const res = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ jsonrpc: '2.0', id: 1, method, params }),
        signal: AbortSignal.timeout(6500),
      });
      if (!res.ok) continue;
      const json = (await res.json()) as { result?: T; error?: unknown };
      if (json && !json.error && json.result !== undefined) {
        return json.result;
      }
    } catch {
      // fallback to next RPC
    }
  }
  return null;
}

export async function inspectSolanaMintAuthorities(mint: string): Promise<MintAuthorityAudit | null> {
  const result = await rpcRequest<{
    value?: {
      owner?: string;
      data?: {
        program?: string;
        parsed?: {
          info?: {
            mintAuthority?: string | null;
            freezeAuthority?: string | null;
            extensions?: Array<{ extension?: string }>;
          };
        };
      };
    } | null;
  }>(MAINNET_RPCS, 'getAccountInfo', [mint, { encoding: 'jsonParsed' }]);

  const value = result?.value;
  if (!value) return null;

  const info = value.data?.parsed?.info;
  const extensions = info?.extensions ?? [];
  const riskyExtensions = ['permanentDelegate', 'nonTransferable', 'transferHook'];
  const token2022RiskFlags = extensions
    .map((e) => e.extension || '')
    .filter((name) => riskyExtensions.includes(name));

  const mintAuthority = info?.mintAuthority ?? null;
  const freezeAuthority = info?.freezeAuthority ?? null;

  return {
    mint,
    program: value.data?.program || 'spl-token',
    mintAuthority,
    freezeAuthority,
    isImmutableMint: mintAuthority === null,
    isFreezeDisabled: freezeAuthority === null,
    token2022RiskFlags,
  };
}

export async function fetchWalletBalancesAndHoldings(address: string) {
  const [devnetBal, mainnetBal, splTokens] = await Promise.all([
    rpcRequest<{ value: number }>(DEVNET_RPCS, 'getBalance', [address]),
    rpcRequest<{ value: number }>(MAINNET_RPCS, 'getBalance', [address]),
    rpcRequest<{
      value: Array<{
        account?: {
          data?: {
            parsed?: {
              info?: {
                mint?: string;
                tokenAmount?: { uiAmount?: number | null; decimals?: number };
              };
            };
          };
        };
      }>;
    }>(MAINNET_RPCS, 'getTokenAccountsByOwner', [
      address,
      { programId: 'TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA' },
      { encoding: 'jsonParsed' },
    ]),
  ]);

  const holdings: RpcHolding[] = [];
  for (const item of splTokens?.value ?? []) {
    const info = item.account?.data?.parsed?.info;
    const mint = info?.mint;
    const uiAmount = info?.tokenAmount?.uiAmount ?? 0;
    const decimals = info?.tokenAmount?.decimals ?? 0;
    if (mint && uiAmount > 0) {
      holdings.push({ mint, uiAmount, decimals });
    }
  }

  return {
    devnetSol: Number(((devnetBal?.value ?? 0) / 1e9).toFixed(4)),
    mainnetSol: Number(((mainnetBal?.value ?? 0) / 1e9).toFixed(4)),
    holdings,
  };
}
