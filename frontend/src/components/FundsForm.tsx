import { useRef, useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api, errorMessage } from '../api/client'
import { isValidAmount } from '../lib/money'

type Kind = 'deposit' | 'withdraw'

export function FundsForm({ accountId }: { accountId: number }) {
  const queryClient = useQueryClient()
  const [kind, setKind] = useState<Kind>('deposit')
  const [amount, setAmount] = useState('')
  // One key per intent: retrying the same input reuses it, changing the input creates a new one
  const keyRef = useRef(crypto.randomUUID())

  const mutation = useMutation({
    mutationFn: () =>
      kind === 'deposit'
        ? api.deposit(accountId, amount, keyRef.current)
        : api.withdraw(accountId, amount, keyRef.current),
    onSuccess: async () => {
      keyRef.current = crypto.randomUUID()
      setAmount('')
      await queryClient.invalidateQueries({ queryKey: ['account', accountId] })
      await queryClient.invalidateQueries({ queryKey: ['history', accountId] })
    },
  })

  const valid = isValidAmount(amount)

  function changeInput(update: () => void) {
    keyRef.current = crypto.randomUUID()
    mutation.reset()
    update()
  }

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault()
        if (valid) mutation.mutate()
      }}
    >
      <label>
        <input
          type="radio"
          checked={kind === 'deposit'}
          onChange={() => changeInput(() => setKind('deposit'))}
        />{' '}
        Deposit
      </label>{' '}
      <label>
        <input
          type="radio"
          checked={kind === 'withdraw'}
          onChange={() => changeInput(() => setKind('withdraw'))}
        />{' '}
        Withdraw
      </label>{' '}
      <input
        value={amount}
        onChange={(e) => changeInput(() => setAmount(e.target.value.trim()))}
        inputMode="decimal"
        placeholder="Amount, e.g. 10.50"
        aria-label="Amount"
      />{' '}
      <button type="submit" disabled={!valid || mutation.isPending}>
        {mutation.isPending ? 'Sending…' : 'Submit'}
      </button>
      {amount !== '' && !valid && (
        <p role="alert">Enter a positive amount with at most four decimals.</p>
      )}
      {mutation.isError && <p role="alert">{errorMessage(mutation.error)}</p>}
    </form>
  )
}