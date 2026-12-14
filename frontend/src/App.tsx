import { useState } from 'react'

type Account = {
  id: number
  ownerName: string
  currency: string
  balance: number
  createdAt: string
}

export default function App() {
  const [id, setId] = useState('1')
  const [account, setAccount] = useState<Account | null>(null)
  const [error, setError] = useState<string | null>(null)

  async function lookup() {
    setError(null)
    setAccount(null)
    try {
      const res = await fetch(`/api/accounts/${id}`)
      if (!res.ok) {
        const problem = await res.json().catch(() => null)
        setError(problem?.detail ?? `Request failed with status ${res.status}`)
        return
      }
      setAccount(await res.json())
    } catch {
      setError('Could not reach the server')
    }
  }

  return (
    <main style={{ maxWidth: 480, margin: '2rem auto', fontFamily: 'sans-serif' }}>
      <h1>Ledger</h1>
      <label>
        Account id <input value={id} onChange={(e) => setId(e.target.value)} />
      </label>{' '}
      <button onClick={lookup}>Look up</button>
      {error && <p role="alert">{error}</p>}
      {account && (
        <dl>
          <dt>Owner</dt>
          <dd>{account.ownerName}</dd>
          <dt>Balance</dt>
          <dd>
            {account.balance} {account.currency}
          </dd>
        </dl>
      )}
    </main>
  )
}