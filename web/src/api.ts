import { QueryClient, useQuery } from '@tanstack/react-query'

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

/** A non-OK reply from the API, carrying the server's problem detail (RFC 9457) when it sent one. */
export class ProblemError extends Error {
  readonly status: number
  readonly title: string
  readonly detail: string | undefined

  constructor(status: number, title: string, detail?: string, options?: ErrorOptions) {
    super(detail ?? title, options)
    this.name = 'ProblemError'
    this.status = status
    this.title = title
    this.detail = detail
  }
}

type ProblemDetail = { title?: string; detail?: string }

async function toProblemError(response: Response): Promise<ProblemError> {
  const statusText = response.statusText || `HTTP ${response.status}`
  if (!response.headers.get('Content-Type')?.includes('application/problem+json')) {
    return new ProblemError(response.status, statusText)
  }
  try {
    const problem = (await response.json()) as ProblemDetail
    return new ProblemError(response.status, problem.title ?? statusText, problem.detail)
  } catch (cause) {
    return new ProblemError(response.status, statusText, undefined, { cause })
  }
}

/** The only code that calls fetch. */
export async function getJson<T>(path: string): Promise<T> {
  const response = await fetch(path, { headers: { Accept: 'application/json' } })
  if (!response.ok) {
    throw await toProblemError(response)
  }
  return (await response.json()) as T
}

export function getAccounts(): Promise<AccountList> {
  return getJson<AccountList>('/api/accounts')
}

export function useAccounts() {
  return useQuery({ queryKey: ['accounts'], queryFn: getAccounts })
}

/**
 * Retry once for a network blip or a server error, never for a 4xx: asking again
 * won't change the server's mind.
 */
export function retryUnlessClientError(failureCount: number, error: Error): boolean {
  const clientError = error instanceof ProblemError && error.status >= 400 && error.status < 500
  return !clientError && failureCount < 1
}

/** The one QueryClient setup, used by the app and by its tests. */
export function createQueryClient() {
  return new QueryClient({
    defaultOptions: { queries: { retry: retryUnlessClientError, staleTime: 10_000 } },
  })
}
