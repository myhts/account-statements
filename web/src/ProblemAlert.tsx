import type { ReactNode } from 'react'

type Props = {
  title: string
  error: Error
  children?: ReactNode
}

/** A failure as the user reads it: what could not be done, the server's reason, then any extras. */
function ProblemAlert({ title, error, children }: Props) {
  return (
    <div role="alert" className="alert">
      <p className="alert-title">{title}</p>
      <p>{error.message}</p>
      {children}
    </div>
  )
}

export default ProblemAlert
