export function hideWalletOnlyInventoryState<T>(payload: T): T {
  const value = payload as { walletAddress?: unknown; accounts?: Array<Record<string, unknown>> };
  if (!value || !Array.isArray(value.accounts)) return payload;
  const accounts: Array<Record<string, unknown>> = value.accounts.map((account) => {
    if (account.exclusionReason !== 'pinned by user') return { ...account, pinned: false };
    const closeAuthority = typeof account.closeAuthority === 'string' && account.closeAuthority ? account.closeAuthority : account.owner;
    if (typeof value.walletAddress === 'string' && closeAuthority !== value.walletAddress) {
      return { ...account, pinned: false, excluded: true, exclusionReason: 'close authority differs' };
    }
    if (account.nftLike === true) return { ...account, pinned: false, excluded: true, exclusionReason: 'NFT-like holding is excluded' };
    if (account.state === 'frozen') return { ...account, pinned: false, excluded: true, exclusionReason: 'frozen account' };
    return { ...account, pinned: false, excluded: false, exclusionReason: null };
  });
  const reclaimableLamports = accounts
    .filter((account) => account.excluded !== true && account.state !== 'frozen')
    .reduce((sum, account) => sum + Number(account.lamports ?? 0), 0);
  return { ...value, accounts, reclaimableLamports, reclaimableSol: reclaimableLamports / 1_000_000_000 } as T;
}
