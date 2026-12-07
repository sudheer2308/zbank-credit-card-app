export interface RecentApplication {
  id: string;
  name: string;
  createdAt: string;
}

const key = (username: string) => `zbank.recent.${username}`;

export function getRecent(username: string): RecentApplication[] {
  try {
    return JSON.parse(window.localStorage.getItem(key(username)) ?? '[]') as RecentApplication[];
  } catch {
    return [];
  }
}

export function addRecent(username: string, entry: RecentApplication): void {
  const next = [entry, ...getRecent(username).filter((r) => r.id !== entry.id)].slice(0, 10);
  window.localStorage.setItem(key(username), JSON.stringify(next));
}
