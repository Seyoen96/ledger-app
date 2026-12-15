import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { api, errorMessage } from '../api/client'

const CURRENCIES = ['NOK', 'EUR', 'USD', 'KRW']

export function CreateAccountForm({ onCreated }: { onCreated: (id: number) => void }) {
  const [ownerName, setOwnerName] = useState('')
  const [currency, setCurrency] = useState(CURRENCIES[0])

  const mutation = useMutation({
    mutationFn: () => api.createAccount({ ownerName: ownerName.trim(), currency }),
    onSuccess: (account) => {
      setOwnerName('')
      onCreated(account.id)
    },
  })

  return (
    <section>
      <h2>Create account</h2>
      <form
        onSubmit={(e) => {
          e.preventDefault()
          mutation.mutate()
        }}
      >
        <label>
          Owner{' '}
          <input
            value={ownerName}
            onChange={(e) => setOwnerName(e.target.value)}
            maxLength={100}
            required
          />
        </label>{' '}
        <label>
          Currency{' '}
          <select value={currency} onChange={(e) => setCurrency(e.target.value)}>
            {CURRENCIES.map((c) => (
              <option key={c} value={c}>
                {c}
              </option>
            ))}
          </select>
        </label>{' '}
        <button type="submit" disabled={mutation.isPending}>
          Create
        </button>
      </form>
      {mutation.isError && <p role="alert">{errorMessage(mutation.error)}</p>}
    </section>
  )
}