import { formatMoney } from '../lib/money'
import type { Account, CreateAccountRequest, LedgerEntry, Page, Transfer } from './types'

type Problem = {
  title?: string
  detail?: string
  status?: number
  errors?: Record<string, string>
  shortfall?: string
}

export class ApiError extends Error {
  status: number
  problem: Problem | null

  constructor(status: number, problem: Problem | null, message: string) {
    super(message)
    this.status = status
    this.problem = problem
  }
}

function describe(problem: Problem | null, status: number): string {
  if (problem?.errors) {
    return Object.entries(problem.errors)
      .map(([field, message]) => `${field}: ${message}`)
      .join(', ')
  }
  if (problem?.detail && problem.shortfall) {
    return `${problem.detail} (short by ${formatMoney(problem.shortfall)})`
  }
  return problem?.detail ?? `Request failed with status ${status}`
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let response: Response
  try {
    response = await fetch(path, init)
  } catch {
    throw new ApiError(0, null, 'Could not reach the server')
  }
  if (!response.ok) {
    const problem: Problem | null = await response.json().catch(() => null)
    throw new ApiError(response.status, problem, describe(problem, response.status))
  }
  return (await response.json()) as T
}

export function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : 'Unexpected error'
}

const jsonHeaders = { 'Content-Type': 'application/json' }

function moveFunds(path: string, amount: string, idempotencyKey: string) {
  return request<Transfer>(path, {
    method: 'POST',
    headers: { ...jsonHeaders, 'Idempotency-Key': idempotencyKey },
    body: JSON.stringify({ amount }),
  })
}

export const api = {
  createAccount: (body: CreateAccountRequest) =>
    request<Account>('/api/accounts', {
      method: 'POST',
      headers: jsonHeaders,
      body: JSON.stringify(body),
    }),

  getAccount: (id: number) => request<Account>(`/api/accounts/${id}`),

  getHistory: (id: number, page: number, size: number) =>
    request<Page<LedgerEntry>>(`/api/accounts/${id}/entries?page=${page}&size=${size}`),

  deposit: (id: number, amount: string, idempotencyKey: string) =>
    moveFunds(`/api/accounts/${id}/deposits`, amount, idempotencyKey),

  withdraw: (id: number, amount: string, idempotencyKey: string) =>
    moveFunds(`/api/accounts/${id}/withdrawals`, amount, idempotencyKey),

  transfer: (fromAccountId: number, toAccountId: number, amount: string, idempotencyKey: string) =>
    request<Transfer>('/api/transfers', {
      method: 'POST',
      headers: { ...jsonHeaders, 'Idempotency-Key': idempotencyKey },
      body: JSON.stringify({ fromAccountId, toAccountId, amount }),
    }),
}