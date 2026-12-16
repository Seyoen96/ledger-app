import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { api, errorMessage } from '../api/client'
import { formatMoney } from '../lib/money'

const PAGE_SIZE = 10

export function HistoryPanel({ accountId }: { accountId: number }) {
  const [page, setPage] = useState(0)

  const { data, isPending, isError, error, isFetching } = useQuery({
    queryKey: ['history', accountId, page],
    queryFn: () => api.getHistory(accountId, page, PAGE_SIZE),
    placeholderData: keepPreviousData,
  })

  const account = useQuery({ queryKey: ['account', accountId], queryFn: () => api.getAccount(accountId) })

  if (isPending) return <p>Loading history…</p>
  if (isError) return <p role="alert">{errorMessage(error)}</p>

  return (
    <section>
      <h2>History</h2>
      {data.items.length === 0 ? (
        <p>No transactions yet.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Time</th>
              <th>Direction</th>
              <th className="amount">Amount</th>
              <th className="amount">Balance after</th>
              <th>Transfer</th>
            </tr>
          </thead>
          <tbody>
            {data.items.map((entry) => (
              <tr key={entry.id}>
                <td>{new Date(entry.createdAt).toLocaleString()}</td>
                <td>{entry.direction === 'CREDIT' ? 'In' : 'Out'}</td>
                <td className="amount">{formatMoney(entry.amount)} {account.data?.currency}</td>
                <td className="amount">{formatMoney(entry.balanceAfter)} {account.data?.currency}</td>
                <td>#{entry.transferId}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      <p>
        <button onClick={() => setPage((p) => Math.max(0, p - 1))} disabled={page === 0}>
          Previous
        </button>{' '}
        <span>
          Page {data.page + 1} of {Math.max(1, data.totalPages)}
        </span>{' '}
        <button onClick={() => setPage((p) => p + 1)} disabled={page + 1 >= data.totalPages}>
          Next
        </button>
        {isFetching && <span> Updating…</span>}
      </p>
    </section>
  )
}