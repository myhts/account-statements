import { QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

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
  /** The blockers a refused submission names; empty for every other problem. */
  readonly blockers: Blocker[]

  constructor(
    status: number,
    title: string,
    detail?: string,
    blockers: Blocker[] = [],
    options?: ErrorOptions,
  ) {
    super(detail ?? title, options)
    this.name = 'ProblemError'
    this.status = status
    this.title = title
    this.detail = detail
    this.blockers = blockers
  }
}

type ProblemDetail = { title?: string; detail?: string; blockers?: Blocker[] }

async function toProblemError(response: Response): Promise<ProblemError> {
  const statusText = response.statusText || `HTTP ${response.status}`
  if (!response.headers.get('Content-Type')?.includes('application/problem+json')) {
    return new ProblemError(response.status, statusText)
  }
  try {
    const problem = (await response.json()) as ProblemDetail
    return new ProblemError(
      response.status,
      problem.title ?? statusText,
      problem.detail,
      problem.blockers,
    )
  } catch (cause) {
    return new ProblemError(response.status, statusText, undefined, [], { cause })
  }
}

/** The only code that calls fetch. */
export async function sendJson<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  const init: RequestInit = { method, headers }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    init.body = JSON.stringify(body)
  }
  const response = await fetch(path, init)
  if (!response.ok) {
    throw await toProblemError(response)
  }
  // A remove answers 204 with no body: there is nothing to parse, and reading it would throw.
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

export function getJson<T>(path: string): Promise<T> {
  return sendJson<T>('GET', path)
}

const accountsKey = ['accounts'] as const

export function getAccounts(): Promise<AccountList> {
  return getJson<AccountList>('/api/accounts')
}

export function useAccounts() {
  return useQuery({ queryKey: accountsKey, queryFn: getAccounts })
}

export type StatementUpload = Statement & { accountId: number }

/** The reply's list is not put in the cache: the page reads the list again, as after every action. */
export function useUploadStatement() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ accountId, fileName, statementDate }: StatementUpload) =>
      sendJson<AccountList>('PUT', `/api/accounts/${accountId}/statement`, {
        fileName,
        statementDate,
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: accountsKey }),
  })
}

export type Provider = { id: number; name: string }

const providersKey = ['providers'] as const

/** The providers not yet added, by name. */
export function useProviders() {
  return useQuery({
    queryKey: providersKey,
    queryFn: () => getJson<Provider[]>('/api/providers'),
  })
}

/**
 * An add or a remove changes both lists: a provider moves between the accounts and the providers
 * not yet added. The providers are read again only while the add panel is open to show them.
 */
function useReadListsAgain() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: accountsKey }),
      queryClient.invalidateQueries({ queryKey: providersKey }),
    ])
}

export function useAddAccounts() {
  const readListsAgain = useReadListsAgain()
  return useMutation({
    mutationFn: (providerIds: number[]) =>
      sendJson<AccountList>('POST', '/api/accounts', { providerIds }),
    onSuccess: readListsAgain,
  })
}

/** Takes the whole account, so the page can name the provider when the remove is done. */
export function useRemoveAccount() {
  const readListsAgain = useReadListsAgain()
  return useMutation({
    mutationFn: (account: Account) => sendJson<void>('DELETE', `/api/accounts/${account.id}`),
    onSuccess: readListsAgain,
  })
}

export type Submission = { submittedAt: string }

/** A refusal (422) means the list changed behind the page, so the page reads it again. */
export function useSubmission() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => sendJson<Submission>('POST', '/api/submission'),
    onError: (error) => {
      if (error instanceof ProblemError && error.status === 422) {
        return queryClient.invalidateQueries({ queryKey: accountsKey })
      }
    },
  })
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
