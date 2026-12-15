export type Account = {
  id: number
  ownerName: string
  currency: string
  balance: string
  createdAt: string
}

export type Transfer = {
  id: number
  fromAccountId: number
  toAccountId: number
  amount: string
  currency: string
  status: 'PENDING' | 'COMPLETED' | 'FAILED'
  failureReason: string | null
  createdAt: string
}

export type LedgerEntry = {
  id: number
  transferId: number
  direction: 'DEBIT' | 'CREDIT'
  amount: string
  balanceAfter: string
  createdAt: string
}

export type Page<T> = {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type CreateAccountRequest = {
  ownerName: string
  currency: string
}