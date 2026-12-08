import { QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import { afterAll, afterEach, beforeAll, expect, test } from 'vitest'
import { createQueryClient } from './api.ts'
import App from './App.tsx'

// The spec's seed, as the server sends it: Barclays uploaded, HSBC missing,
// Vanguard outdated, Fidelity uploaded.
const seedList = {
  accounts: [
    {
      id: 1,
      providerId: 1,
      providerName: 'Barclays',
      status: 'UPLOADED',
      statement: { fileName: 'barclays-november.pdf', statementDate: '2026-11-08' },
    },
    { id: 2, providerId: 2, providerName: 'HSBC', status: 'MISSING', statement: null },
    {
      id: 3,
      providerId: 3,
      providerName: 'Vanguard',
      status: 'OUTDATED',
      statement: { fileName: 'vanguard-august.pdf', statementDate: '2026-08-08' },
    },
    {
      id: 4,
      providerId: 4,
      providerName: 'Fidelity',
      status: 'UPLOADED',
      statement: { fileName: 'fidelity-november.pdf', statementDate: '2026-11-24' },
    },
  ],
  ready: 2,
  total: 4,
  canSubmit: false,
  blockers: [
    { providerName: 'HSBC', status: 'MISSING' },
    { providerName: 'Vanguard', status: 'OUTDATED' },
  ],
}

const server = setupServer(http.get('/api/accounts', () => HttpResponse.json(seedList)))

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
afterEach(() => {
  cleanup()
  server.resetHandlers()
})
afterAll(() => server.close())

// The production client and its retry policy; only the wait between retries is cut.
function renderPage() {
  const queryClient = createQueryClient()
  queryClient.setDefaultOptions({
    ...queryClient.getDefaultOptions(),
    queries: { ...queryClient.getDefaultOptions().queries, retryDelay: 0 },
  })
  render(
    <QueryClientProvider client={queryClient}>
      <App />
    </QueryClientProvider>,
  )
}

// Each body row as the user reads it: provider, status, statement file name.
// The cells after those hold the row's actions.
function rowsShown() {
  const table = screen.getByRole('table', { name: 'Accounts' })
  return within(table)
    .getAllByRole('row')
    .map((row) =>
      within(row)
        .queryAllByRole('cell')
        .slice(0, 3)
        .map((cell) => cell.textContent),
    )
    .filter((cells) => cells.length > 0)
}

test('lists each account with its status and statement, and reads 2 of 4 ready', async () => {
  renderPage()

  expect(await screen.findByText('2 of 4 ready')).toBeTruthy()
  expect(rowsShown()).toEqual([
    ['Barclays', 'Uploaded', 'barclays-november.pdf'],
    ['HSBC', 'Missing', ''],
    ['Vanguard', 'Outdated', 'vanguard-august.pdf'],
    ['Fidelity', 'Uploaded', 'fidelity-november.pdf'],
  ])
})

// The text that describes an element, through its aria-describedby.
function descriptionOf(element: HTMLElement) {
  const ids = element.getAttribute('aria-describedby')?.split(' ') ?? []
  return ids.map((id) => document.getElementById(id)?.textContent).join(' ')
}

test('Submit is off on the 2 of 4 ready list, with the reason beside it', async () => {
  renderPage()
  await screen.findByText('2 of 4 ready')

  const submit = screen.getByRole('button', { name: 'Submit' }) as HTMLButtonElement
  expect(submit.disabled).toBe(true)
  expect(descriptionOf(submit)).toBe(
    "You can't submit yet: HSBC is Missing, Vanguard is Outdated",
  )
})

test('scenario 10: uploading a statement on a Missing account makes it Uploaded and the count goes up', async () => {
  const user = userEvent.setup()
  const hsbcUploaded = {
    ...seedList,
    accounts: seedList.accounts.map((account) =>
      account.providerName === 'HSBC'
        ? {
            ...account,
            status: 'UPLOADED',
            statement: { fileName: 'hsbc-november.pdf', statementDate: '2026-11-30' },
          }
        : account,
    ),
    ready: 3,
    blockers: [{ providerName: 'Vanguard', status: 'OUTDATED' }],
  }
  let list = seedList
  let uploaded: unknown
  server.use(
    http.get('/api/accounts', () => HttpResponse.json(list)),
    http.put('/api/accounts/2/statement', async ({ request }) => {
      uploaded = await request.json()
      list = hsbcUploaded
      return HttpResponse.json(hsbcUploaded)
    }),
  )
  renderPage()
  await screen.findByText('2 of 4 ready')

  await user.click(screen.getByRole('button', { name: 'Upload statement for HSBC' }))
  const form = screen.getByRole('form', { name: 'Upload a statement for HSBC' })
  await user.upload(
    within(form).getByLabelText('Statement file'),
    new File(['%PDF'], 'hsbc-november.pdf', { type: 'application/pdf' }),
  )
  await user.type(within(form).getByLabelText('Statement date'), '2026-11-30')
  // user-event picks a file by overriding the input's `files` and `value` getters on the element,
  // but jsdom's `required` check reads its own internal file list, which stays empty (jsdom has no
  // DataTransfer to fill it). So the file input is still `valueMissing` and a click on Upload
  // would not send the form. The form is sent directly instead.
  fireEvent.submit(form)

  expect(await screen.findByText('3 of 4 ready')).toBeTruthy()
  expect(uploaded).toEqual({ fileName: 'hsbc-november.pdf', statementDate: '2026-11-30' })
  expect(rowsShown()).toContainEqual(['HSBC', 'Uploaded', 'hsbc-november.pdf'])
})

test('scenario 9: when the list changed behind the page, a refused Submit shows the blockers and reads the list again', async () => {
  const user = userEvent.setup()
  const allReady = {
    ...seedList,
    accounts: seedList.accounts.filter((account) => account.status === 'UPLOADED'),
    ready: 2,
    total: 2,
    canSubmit: true,
    blockers: [],
  }
  let list: typeof seedList = allReady
  server.use(
    http.get('/api/accounts', () => HttpResponse.json(list)),
    http.post('/api/submission', () =>
      HttpResponse.json(
        {
          title: 'Unprocessable Entity',
          status: 422,
          detail: 'Your statements are not ready to submit.',
          blockers: seedList.blockers,
        },
        { status: 422, headers: { 'Content-Type': 'application/problem+json' } },
      ),
    ),
  )
  renderPage()
  await screen.findByText('2 of 2 ready')

  list = seedList
  await user.click(screen.getByRole('button', { name: 'Submit' }))

  const alert = await screen.findByRole('alert')
  expect(within(alert).getByText('Your statements are not ready to submit.')).toBeTruthy()
  expect(within(alert).getByText('HSBC is Missing')).toBeTruthy()
  expect(within(alert).getByText('Vanguard is Outdated')).toBeTruthy()
  expect(await screen.findByText('2 of 4 ready')).toBeTruthy()
  expect(rowsShown()).toEqual([
    ['Barclays', 'Uploaded', 'barclays-november.pdf'],
    ['HSBC', 'Missing', ''],
    ['Vanguard', 'Outdated', 'vanguard-august.pdf'],
    ['Fidelity', 'Uploaded', 'fidelity-november.pdf'],
  ])
})

test('Submit is off while a submission is being sent, then the page says it was submitted', async () => {
  const user = userEvent.setup()
  const allReady = {
    ...seedList,
    accounts: seedList.accounts.filter((account) => account.status === 'UPLOADED'),
    ready: 2,
    total: 2,
    canSubmit: true,
    blockers: [],
  }
  let answerSubmission = () => {}
  const submissionAnswered = new Promise<void>((resolve) => {
    answerSubmission = resolve
  })
  server.use(
    http.get('/api/accounts', () => HttpResponse.json(allReady)),
    http.post('/api/submission', async () => {
      await submissionAnswered
      return HttpResponse.json({ submittedAt: '2026-12-08T10:15:00Z' })
    }),
  )
  renderPage()
  await screen.findByText('2 of 2 ready')

  const submit = screen.getByRole('button', { name: 'Submit' }) as HTMLButtonElement
  expect(submit.disabled).toBe(false)
  await user.click(submit)
  expect(submit.disabled).toBe(true)

  answerSubmission()
  const message = screen.getByRole('status')
  expect(await within(message).findByText('Your statements were submitted.')).toBeTruthy()
  expect(message.querySelector('time')?.getAttribute('dateTime')).toBe('2026-12-08T10:15:00Z')
})

test('an empty list says so', async () => {
  server.use(
    http.get('/api/accounts', () =>
      HttpResponse.json({ accounts: [], ready: 0, total: 0, canSubmit: false, blockers: [] }),
    ),
  )
  renderPage()

  const message = screen.getByRole('status')
  expect(await within(message).findByText('No accounts yet.')).toBeTruthy()
  expect(screen.getByText('0 of 0 ready')).toBeTruthy()
  expect(screen.queryByRole('table', { name: 'Accounts' })).toBeNull()
})

test('scenario 19: showing only Missing hides the other rows and leaves the count alone', async () => {
  const user = userEvent.setup()
  renderPage()
  await screen.findByText('2 of 4 ready')

  await user.selectOptions(screen.getByRole('combobox', { name: 'Show' }), 'Missing')

  expect(rowsShown()).toEqual([['HSBC', 'Missing', '']])
  expect(screen.getByText('2 of 4 ready')).toBeTruthy()
})

test('a filter that matches no account says so, and leaves the count alone', async () => {
  const user = userEvent.setup()
  const nothingOutdated = {
    ...seedList,
    accounts: seedList.accounts.filter((account) => account.status !== 'OUTDATED'),
    ready: 2,
    total: 3,
  }
  server.use(http.get('/api/accounts', () => HttpResponse.json(nothingOutdated)))
  renderPage()
  await screen.findByText('2 of 3 ready')

  await user.selectOptions(screen.getByRole('combobox', { name: 'Show' }), 'Outdated')

  expect(within(screen.getByRole('status')).getByText('No accounts match this filter.')).toBeTruthy()
  expect(screen.queryByRole('table', { name: 'Accounts' })).toBeNull()
  expect(screen.getByText('2 of 3 ready')).toBeTruthy()
})

test('scenario 20: while the list is loading, the page says so', async () => {
  let sendList = () => {}
  const listSent = new Promise<void>((resolve) => {
    sendList = resolve
  })
  server.use(
    http.get('/api/accounts', async () => {
      await listSent
      return HttpResponse.json(seedList)
    }),
  )
  renderPage()

  expect(screen.getByRole('status').textContent).toBe('Loading your accounts…')

  sendList()
  expect(await screen.findByText('2 of 4 ready')).toBeTruthy()
  expect(screen.getByRole('status').textContent).toBe('')
})

function problem(status: number, title: string, detail: string) {
  return HttpResponse.json(
    { title, status, detail },
    { status, headers: { 'Content-Type': 'application/problem+json' } },
  )
}

test('scenario 20: when the list fails to load, the page says why and Try again reloads it', async () => {
  const user = userEvent.setup()
  let serverDown = true
  server.use(
    http.get('/api/accounts', () =>
      serverDown
        ? problem(500, 'Internal Server Error', 'The account store is not answering.')
        : HttpResponse.json(seedList),
    ),
  )
  renderPage()

  const alert = await screen.findByRole('alert')
  expect(within(alert).getByText('Could not load your accounts.')).toBeTruthy()
  expect(within(alert).getByText('The account store is not answering.')).toBeTruthy()
  expect(screen.queryByRole('table', { name: 'Accounts' })).toBeNull()

  serverDown = false
  await user.click(within(alert).getByRole('button', { name: 'Try again' }))

  expect(await screen.findByText('2 of 4 ready')).toBeTruthy()
  expect(screen.queryByRole('alert')).toBeNull()
  expect(screen.getByRole('status').textContent).toBe('')
})

test('a server error is retried once, so a blip never shows the failure', async () => {
  server.use(
    http.get('/api/accounts', () => problem(503, 'Service Unavailable', 'Restarting.'), {
      once: true,
    }),
  )
  renderPage()

  expect(await screen.findByText('2 of 4 ready')).toBeTruthy()
  expect(screen.queryByRole('alert')).toBeNull()
})

test('a client error is not retried: asking again would get the same answer', async () => {
  let requests = 0
  server.use(
    http.get('/api/accounts', () => {
      requests += 1
      return problem(403, 'Forbidden', 'You may not see these accounts.')
    }),
  )
  renderPage()

  const alert = await screen.findByRole('alert')
  expect(within(alert).getByText('You may not see these accounts.')).toBeTruthy()
  expect(requests).toBe(1)
})

// The providers not yet added, by name, as the server sends them.
const providersNotAdded = [
  { id: 5, name: 'AJ Bell' },
  { id: 6, name: 'Aviva' },
  { id: 7, name: 'Hargreaves Lansdown' },
  { id: 8, name: 'Legal & General' },
  { id: 9, name: 'Lloyds Bank' },
  { id: 10, name: 'Nationwide' },
  { id: 11, name: 'NatWest' },
  { id: 12, name: 'Santander' },
]

test('scenario 14: adding several providers sends one request, and they appear as Missing at the end of the list', async () => {
  const user = userEvent.setup()
  const avivaAndLloydsAdded = {
    ...seedList,
    accounts: [
      ...seedList.accounts,
      { id: 5, providerId: 6, providerName: 'Aviva', status: 'MISSING', statement: null },
      { id: 6, providerId: 9, providerName: 'Lloyds Bank', status: 'MISSING', statement: null },
    ],
    ready: 2,
    total: 6,
    blockers: [
      ...seedList.blockers,
      { providerName: 'Aviva', status: 'MISSING' },
      { providerName: 'Lloyds Bank', status: 'MISSING' },
    ],
  }
  let list = seedList
  const posted: unknown[] = []
  server.use(
    http.get('/api/accounts', () => HttpResponse.json(list)),
    http.get('/api/providers', () => HttpResponse.json(providersNotAdded)),
    http.post('/api/accounts', async ({ request }) => {
      posted.push(await request.json())
      list = avivaAndLloydsAdded
      return HttpResponse.json(avivaAndLloydsAdded, { status: 201 })
    }),
  )
  renderPage()
  await screen.findByText('2 of 4 ready')

  await user.click(screen.getByRole('button', { name: 'Add provider' }))
  const panel = screen.getByRole('region', { name: 'Add providers' })
  const search = within(panel).getByRole('searchbox', { name: 'Search providers' })
  // The search ignores case, and a pick the search hides stays picked.
  await user.type(search, 'AVI')
  await user.click(await within(panel).findByRole('checkbox', { name: 'Aviva' }))
  expect(within(panel).getAllByRole('checkbox')).toHaveLength(1)
  await user.clear(search)
  await user.type(search, 'lloyds')
  await user.click(within(panel).getByRole('checkbox', { name: 'Lloyds Bank' }))
  await user.click(within(panel).getByRole('button', { name: 'Add' }))

  expect(await screen.findByText('2 of 6 ready')).toBeTruthy()
  expect(posted).toEqual([{ providerIds: [6, 9] }])
  expect(rowsShown()).toEqual([
    ['Barclays', 'Uploaded', 'barclays-november.pdf'],
    ['HSBC', 'Missing', ''],
    ['Vanguard', 'Outdated', 'vanguard-august.pdf'],
    ['Fidelity', 'Uploaded', 'fidelity-november.pdf'],
    ['Aviva', 'Missing', ''],
    ['Lloyds Bank', 'Missing', ''],
  ])
  expect(within(screen.getByRole('status')).getByText('Added 2 providers.')).toBeTruthy()
  expect(screen.queryByRole('region', { name: 'Add providers' })).toBeNull()
})

test('scenario 18: removing the last blocker makes Submit available', async () => {
  const user = userEvent.setup()
  const hsbcTheOnlyBlocker = {
    ...seedList,
    accounts: seedList.accounts.filter((account) => account.status !== 'OUTDATED'),
    ready: 2,
    total: 3,
    blockers: [{ providerName: 'HSBC', status: 'MISSING' }],
  }
  const hsbcRemoved = {
    accounts: seedList.accounts.filter((account) => account.status === 'UPLOADED'),
    ready: 2,
    total: 2,
    canSubmit: true,
    blockers: [],
  }
  let list: typeof seedList = hsbcTheOnlyBlocker
  server.use(
    http.get('/api/accounts', () => HttpResponse.json(list)),
    http.delete('/api/accounts/2', () => {
      list = hsbcRemoved
      return new HttpResponse(null, { status: 204 })
    }),
  )
  renderPage()
  await screen.findByText('2 of 3 ready')
  const submit = screen.getByRole('button', { name: 'Submit' }) as HTMLButtonElement
  expect(submit.disabled).toBe(true)

  await user.click(screen.getByRole('button', { name: 'Remove HSBC' }))

  expect(await screen.findByText('2 of 2 ready')).toBeTruthy()
  expect(rowsShown()).toEqual([
    ['Barclays', 'Uploaded', 'barclays-november.pdf'],
    ['Fidelity', 'Uploaded', 'fidelity-november.pdf'],
  ])
  expect(submit.disabled).toBe(false)
  expect(descriptionOf(submit)).toBe('')
  expect(within(screen.getByRole('status')).getByText('Removed HSBC.')).toBeTruthy()
})
