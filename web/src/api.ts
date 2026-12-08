import { useQuery } from '@tanstack/react-query'

export type StatementStatus = 'MISSING' | 'UPLOADED' | 'OUTDATED'

export type Statement = {
  fileName: string
  statementDate: string
}

export type Account = {
  id: number
  providerId: number
  providerName: string
  status: StatementStatus
  statement: Statement | null
}

export type Blocker = {
  providerName: string
  status: StatementStatus
}

export type AccountList = {
  accounts: Account[]
  ready: number
  total: number
  canSubmit: boolean
  blockers: Blocker[]
}

export const statusLabels: Record<StatementStatus, string> = {
  MISSING: 'Missing',
  UPLOADED: 'Uploaded',
  OUTDATED: 'Outdated',
}

export async function getAccounts(): Promise<AccountList> {
  const response = await fetch('/api/accounts')
  if (!response.ok) {
    throw new Error(`GET /api/accounts answered ${response.status}`)
  }
  return response.json()
}

export function useAccounts() {
  return useQuery({ queryKey: ['accounts'], queryFn: getAccounts })
}
