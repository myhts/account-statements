import { type FormEvent, useId, useState } from 'react'
import type { Statement } from './api.ts'

type Props = {
  providerName: string
  pending: boolean
  onUpload: (statement: Statement) => void
}

/** The file is read only for its name: an upload is a file name and a date. */
function UploadForm({ providerName, pending, onUpload }: Props) {
  const [fileName, setFileName] = useState('')
  const [statementDate, setStatementDate] = useState('')
  const headingId = useId()
  const fileId = useId()
  const dateId = useId()

  function upload(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    onUpload({ fileName, statementDate })
  }

  return (
    <form className="panel" aria-labelledby={headingId} onSubmit={upload}>
      <h2 id={headingId}>Upload a statement for {providerName}</h2>
      <label htmlFor={fileId}>Statement file</label>
      <input
        id={fileId}
        type="file"
        required
        onChange={(event) => setFileName(event.target.files?.[0]?.name ?? '')}
      />
      <label htmlFor={dateId}>Statement date</label>
      <input
        id={dateId}
        type="date"
        required
        value={statementDate}
        onChange={(event) => setStatementDate(event.target.value)}
      />
      <button type="submit" className="btn" disabled={pending}>
        Upload
      </button>
    </form>
  )
}

export default UploadForm
