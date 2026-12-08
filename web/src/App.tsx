import { useId, useState } from 'react'
import { type AccountList, type StatementStatus, statusLabels, useAccounts } from './api.ts'

const allStatuses = 'ALL'
type StatusFilter = StatementStatus | typeof allStatuses

function App() {
  const { data, error, isPending, isError, refetch } = useAccounts()
  const [shown, setShown] = useState<StatusFilter>(allStatuses)
  const filterId = useId()
  const submitReasonId = useId()

  const accounts =
    data?.accounts.filter((account) => shown === allStatuses || account.status === shown) ?? []
  const noAccounts = data?.accounts.length === 0
  const noneMatch = data !== undefined && !noAccounts && accounts.length === 0

  return (
    <main>
      <h1>Connect your accounts</h1>
      <div>
        {/* Always rendered, so screen readers announce each change to it. */}
        <div role="status">
          {isPending && <p>Loading your accounts…</p>}
          {noAccounts && <p>No accounts yet.</p>}
          {noneMatch && <p>No accounts match this filter.</p>}
        </div>
        {isError && (
          <div role="alert">
            <p>Could not load your accounts.</p>
            <p>{error.message}</p>
            <button type="button" onClick={() => refetch()}>
              Try again
            </button>
          </div>
        )}
      </div>
      {data && (
        <>
          <p>
            {data.ready} of {data.total} ready
          </p>
          <label htmlFor={filterId}>Show</label>
          <select
            id={filterId}
            value={shown}
            onChange={(event) => setShown(event.target.value as StatusFilter)}
          >
            <option value={allStatuses}>All statuses</option>
            {Object.entries(statusLabels).map(([status, label]) => (
              <option key={status} value={status}>
                {label}
              </option>
            ))}
          </select>
          {accounts.length > 0 && (
            <table aria-label="Accounts">
              <thead>
                <tr>
                  <th scope="col">Provider</th>
                  <th scope="col">Status</th>
                  <th scope="col">Statement</th>
                </tr>
              </thead>
              <tbody>
                {accounts.map((account) => (
                  <tr key={account.id}>
                    <td>{account.providerName}</td>
                    <td>{statusLabels[account.status]}</td>
                    <td>{account.statement?.fileName}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <button type="button" disabled={!data.canSubmit} aria-describedby={submitReasonId}>
            Submit
          </button>
          <p id={submitReasonId}>{submitReason(data)}</p>
        </>
      )}
    </main>
  )
}

/** Why the set cannot be submitted, in the server's words: its blockers, or none when the list is empty. */
function submitReason({ canSubmit, blockers }: AccountList) {
  if (canSubmit) {
    return ''
  }
  if (blockers.length === 0) {
    return 'Add at least one provider to submit.'
  }
  const named = blockers.map(({ providerName, status }) => `${providerName} is ${statusLabels[status]}`)
  return `You can't submit yet: ${named.join(', ')}`
}

export default App
