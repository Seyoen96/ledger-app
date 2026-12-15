import { useState } from 'react'
import { AccountDetails } from './components/AccountDetails'
import { CreateAccountForm } from './components/CreateAccountForm'
import { HistoryPanel } from './components/HistoryPanel'

export default function App() {
  const [accountId, setAccountId] = useState<number | null>(null)
  const [idInput, setIdInput] = useState('')

  return (
    <main style={{ maxWidth: 720, margin: '2rem auto', padding: '0 1rem' }}>
      <h1>Ledger</h1>

      <CreateAccountForm onCreated={setAccountId} />

      <section>
        <h2>Open an account</h2>
        <form
          onSubmit={(e) => {
            e.preventDefault()
            const id = Number(idInput)
            if (Number.isInteger(id) && id > 0) setAccountId(id)
          }}
        >
          <label>
            Account id{' '}
            <input value={idInput} onChange={(e) => setIdInput(e.target.value)} inputMode="numeric" />
          </label>{' '}
          <button type="submit">Open</button>
        </form>
      </section>

      {accountId !== null && (
        <>
          <AccountDetails key={`details-${accountId}`} accountId={accountId} />
          <HistoryPanel key={`history-${accountId}`} accountId={accountId} />
        </>
      )}
    </main>
  )
}