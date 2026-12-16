import { useQuery } from '@tanstack/react-query'
import { api, errorMessage } from '../api/client'
import { formatMoney } from '../lib/money'
import { FundsForm } from './FundsForm'
import { TransferForm } from './TransferForm'

export function AccountDetails({ accountId }: { accountId: number }) {
  const { data, isPending, isError, error } = useQuery({
    queryKey: ['account', accountId],
    queryFn: () => api.getAccount(accountId),
  })

  if (isPending) return <p>Loading account…</p>
  if (isError) return <p role="alert">{errorMessage(error)}</p>

  return (
    <section>
      <h2>Account #{data.id}</h2>
      <dl>
        <dt>Owner</dt>
        <dd>{data.ownerName}</dd>
        <dt>Balance</dt>
        <dd>
          {formatMoney(data.balance)} {data.currency}
        </dd>
      </dl>
      <FundsForm accountId={data.id} />
      <TransferForm accountId={data.id} currency={data.currency} />
    </section>
  )
}