import { statusLabels, useAccounts } from './api.ts'

function App() {
  const { data } = useAccounts()

  return (
    <main>
      <h1>Connect your accounts</h1>
      {data && (
        <>
          <p>
            {data.ready} of {data.total} ready
          </p>
          <table aria-label="Accounts">
            <thead>
              <tr>
                <th scope="col">Provider</th>
                <th scope="col">Status</th>
                <th scope="col">Statement</th>
              </tr>
            </thead>
            <tbody>
              {data.accounts.map((account) => (
                <tr key={account.id}>
                  <td>{account.providerName}</td>
                  <td>{statusLabels[account.status]}</td>
                  <td>{account.statement?.fileName}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}
    </main>
  )
}

export default App
