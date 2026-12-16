import { useRef, useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api, errorMessage } from '../api/client'
import { isValidAmount } from '../lib/money'

export function TransferForm({ accountId, currency }: { accountId: number; currency: string }) {
  const queryClient = useQueryClient()
  const [toInput, setToInput] = useState('')
  const [amount, setAmount] = useState('')
  const keyRef = useRef(crypto.randomUUID())

  const toAccountId = Number(toInput)
  const toValid = Number.isInteger(toAccountId) && toAccountId > 0 && toAccountId !== accountId
  const amountValid = isValidAmount(amount)

  const mutation = useMutation({
    mutationFn: () => api.transfer(accountId, toAccountId, amount, keyRef.current),
    onSuccess: async (transfer) => {
      keyRef.current = crypto.randomUUID()
      setToInput('')
      setAmount('')
      await Promise.all(
        [accountId, transfer.toAccountId].flatMap((id) => [
          queryClient.invalidateQueries({ queryKey: ['account', id] }),
          queryClient.invalidateQueries({ queryKey: ['history', id] }),
        ]),
      )
    },
  })

  function changeInput(update: () => void) {
    keyRef.current = crypto.randomUUID()
    mutation.reset()
    update()
  }

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault()
        if (toValid && amountValid) mutation.mutate()
      }}
    >
      <h3>Transfer</h3>
      <label>
        To account{' '}
        <input
          value={toInput}
          onChange={(e) => changeInput(() => setToInput(e.target.value.trim()))}
          inputMode="numeric"
        />
      </label>{' '}
      <label>
        Amount ({currency}){' '}
        <input
          value={amount}
          onChange={(e) => changeInput(() => setAmount(e.target.value.trim()))}
          inputMode="decimal"
          placeholder="e.g. 10.50"
        />
      </label>{' '}
      <button type="submit" disabled={!toValid || !amountValid || mutation.isPending}>
        {mutation.isPending ? 'Sending…' : 'Transfer'}
      </button>
      {toInput !== '' && !toValid && (
        <p role="alert">Enter a valid account id that differs from this account.</p>
      )}
      {amount !== '' && !amountValid && (
        <p role="alert">Enter a positive amount with at most four decimals.</p>
      )}
      {mutation.isError && <p role="alert">{errorMessage(mutation.error)}</p>}
      {mutation.isSuccess && <p role="status">Transfer #{mutation.data.id} completed.</p>}
    </form>
  )
}