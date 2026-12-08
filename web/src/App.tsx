import { useId, useState } from 'react'
import {
  type Account,
  type AccountList,
  type Blocker,
  ProblemError,
  type Statement,
  type StatementStatus,
  statusLabels,
  useAccounts,
  useAddAccounts,
  useRemoveAccount,
  useSubmission,
  useUploadStatement,
} from './api.ts'
import AddProviders from './AddProviders.tsx'
import ProblemAlert from './ProblemAlert.tsx'
import UploadForm from './UploadForm.tsx'
import './App.css'

const allStatuses = 'ALL'
type StatusFilter = StatementStatus | typeof allStatuses

function App() {
  const { data, error, isPending, isError, refetch } = useAccounts()
  const [shown, setShown] = useState<StatusFilter>(allStatuses)
  const countId = useId()
  const filterId = useId()
  const submitReasonId = useId()
  const upload = useUploadStatement()
  const [uploadingFor, setUploadingFor] = useState<number | null>(null)
  const uploadAccount = data?.accounts.find((account) => account.id === uploadingFor)

  const submission = useSubmission()
  const refusedFor =
    submission.error instanceof ProblemError ? submission.error.blockers : ([] as Blocker[])

  const addAccounts = useAddAccounts()
  const [adding, setAdding] = useState(false)
  const addPanelId = useId()
  const removeAccount = useRemoveAccount()

  // Starting an action clears the message the last one left, so only one stands at a time.
  function clearMessages() {
    upload.reset()
    submission.reset()
    addAccounts.reset()
    removeAccount.reset()
  }

  function openUpload(accountId: number) {
    clearMessages()
    setUploadingFor(accountId)
  }

  // Closing the panel leaves the message alone; only opening it starts something new.
  function toggleAdding() {
    if (!adding) {
      clearMessages()
    }
    setAdding(!adding)
  }

  function sendUpload(accountId: number, statement: Statement) {
    clearMessages()
    upload.mutate({ accountId, ...statement }, { onSuccess: () => setUploadingFor(null) })
  }

  function submit() {
    clearMessages()
    submission.mutate()
  }

  // Closing the panel on success also clears its picks; after a failure it stays open with them.
  function add(providerIds: number[]) {
    clearMessages()
    addAccounts.mutate(providerIds, { onSuccess: () => setAdding(false) })
  }

  function remove(account: Account) {
    clearMessages()
    removeAccount.mutate(account)
  }

  const accounts =
    data?.accounts.filter((account) => shown === allStatuses || account.status === shown) ?? []
  const noAccounts = data?.accounts.length === 0
  const noneMatch = data !== undefined && !noAccounts && accounts.length === 0

  return (
    <main className="card">
      <header className="card-head">
        <h1>Connect your accounts</h1>
        {data && (
          <p id={countId} className="count">
            {data.ready} of {data.total} ready
          </p>
        )}
      </header>
      {data && (
        <progress
          className="progress"
          value={data.ready}
          max={data.total}
          aria-labelledby={countId}
        />
      )}
      <div>
        {/* Always rendered, so screen readers announce each change to it. */}
        <div role="status" className="message">
          {isPending && <p>Loading your accounts…</p>}
          {noAccounts && <p>No accounts yet.</p>}
          {noneMatch && <p>No accounts match this filter.</p>}
          {submission.isSuccess && (
            <p>
              Your statements were submitted.{' '}
              <time dateTime={submission.data.submittedAt}>
                {new Date(submission.data.submittedAt).toLocaleString()}
              </time>
            </p>
          )}
          {addAccounts.isSuccess && <p>{addedText(addAccounts.variables.length)}</p>}
          {removeAccount.isSuccess && <p>Removed {removeAccount.variables.providerName}.</p>}
        </div>
        {isError && (
          <ProblemAlert title="Could not load your accounts." error={error}>
            <button type="button" className="btn" onClick={() => refetch()}>
              Try again
            </button>
          </ProblemAlert>
        )}
        {upload.isError && (
          <ProblemAlert title="Could not upload the statement." error={upload.error} />
        )}
        {addAccounts.isError && (
          <ProblemAlert title="Could not add the providers." error={addAccounts.error} />
        )}
        {removeAccount.isError && (
          <ProblemAlert
            title={`Could not remove ${removeAccount.variables.providerName}.`}
            error={removeAccount.error}
          />
        )}
        {submission.isError && (
          <ProblemAlert title="Could not submit." error={submission.error}>
            {refusedFor.length > 0 && (
              <ul>
                {refusedFor.map((blocker) => (
                  <li key={blocker.providerName}>{blockerText(blocker)}</li>
                ))}
              </ul>
            )}
          </ProblemAlert>
        )}
      </div>
      {data && (
        <>
          <div className="filter">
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
          </div>
          {accounts.length > 0 && (
            <table className="accounts" aria-label="Accounts">
              {/* Hidden from sight only: screen readers still read each cell's column. */}
              <thead className="visually-hidden">
                <tr>
                  <th scope="col">Provider</th>
                  <th scope="col">Status</th>
                  <th scope="col" className="file">
                    Statement
                  </th>
                  <th scope="col">Actions</th>
                </tr>
              </thead>
              <tbody>
                {accounts.map((account) => (
                  <tr key={account.id}>
                    <td className="provider">{account.providerName}</td>
                    <td className="status">
                      <span className="pill" data-status={account.status}>
                        {statusLabels[account.status]}
                      </span>
                    </td>
                    <td className="file">{account.statement?.fileName}</td>
                    {/* Short visible text; the aria-label keeps the full name, so it is spoken the same. */}
                    <td className="actions">
                      <button
                        type="button"
                        className="btn"
                        aria-label={`Upload statement for ${account.providerName}`}
                        onClick={() => openUpload(account.id)}
                      >
                        Upload
                      </button>
                      <button
                        type="button"
                        className="btn-icon"
                        aria-label={`Remove ${account.providerName}`}
                        disabled={
                          removeAccount.isPending && removeAccount.variables.id === account.id
                        }
                        onClick={() => remove(account)}
                      >
                        ×
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          {uploadAccount && (
            <UploadForm
              key={uploadAccount.id}
              providerName={uploadAccount.providerName}
              pending={upload.isPending}
              onUpload={(statement) => sendUpload(uploadAccount.id, statement)}
            />
          )}
          {adding && <AddProviders id={addPanelId} pending={addAccounts.isPending} onAdd={add} />}
          <div className="foot">
            <button
              type="button"
              className="btn btn-ghost"
              aria-expanded={adding}
              aria-controls={addPanelId}
              onClick={toggleAdding}
            >
              <span aria-hidden="true">+</span> Add provider
            </button>
            <div className="foot-submit">
              <p id={submitReasonId} className="reason">
                {submitReason(data)}
              </p>
              <button
                type="button"
                className="btn btn-primary"
                disabled={!data.canSubmit || submission.isPending}
                aria-describedby={submitReasonId}
                onClick={submit}
              >
                Submit
              </button>
            </div>
          </div>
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
  return `You can't submit yet: ${blockers.map(blockerText).join(', ')}`
}

function addedText(count: number) {
  return count === 1 ? 'Added 1 provider.' : `Added ${count} providers.`
}

function blockerText({ providerName, status }: Blocker) {
  return `${providerName} is ${statusLabels[status]}`
}

export default App
