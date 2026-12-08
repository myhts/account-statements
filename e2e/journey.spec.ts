import { expect, test } from '@playwright/test'

// One test, in order: the data is in memory and shared, so each step starts from what the last left.
test("the client's journey from the seed to a submission", async ({ page }) => {
  await page.goto('/')

  // The seed: Barclays and Fidelity uploaded, HSBC missing, Vanguard outdated.
  await expect(page.getByText('2 of 4 ready')).toBeVisible()
  const submit = page.getByRole('button', { name: 'Submit', exact: true })
  await expect(submit).toBeDisabled()
  await expect(submit).toHaveAccessibleDescription(
    "You can't submit yet: HSBC is Missing, Vanguard is Outdated",
  )

  // The service refuses an incomplete set even when the screen is bypassed (through the proxy).
  const refused = await page.request.post('/api/submission')
  expect(refused.status()).toBe(422)
  expect((await refused.json()).blockers).toEqual([
    { providerName: 'HSBC', status: 'MISSING' },
    { providerName: 'Vanguard', status: 'OUTDATED' },
  ])

  // Body rows only: the hidden header row is still a row to assistive tech, but it has no cells.
  const rows = page
    .getByRole('table', { name: 'Accounts' })
    .getByRole('row')
    .filter({ has: page.getByRole('cell') })
  const filter = page.getByRole('combobox', { name: 'Show' })
  await expect(rows).toHaveCount(4)
  await filter.selectOption({ label: 'Missing' })
  await expect(rows).toHaveCount(1)
  await expect(rows.getByRole('cell').first()).toHaveText('HSBC')
  await expect(page.getByText('2 of 4 ready')).toBeVisible()
  await filter.selectOption({ label: 'All statuses' })
  await expect(rows).toHaveCount(4)
})
