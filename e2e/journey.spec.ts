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

  // Add AJ Bell and Aviva through the search; the panel closes after Add.
  const addProvider = page.getByRole('button', { name: 'Add provider', exact: true })
  const panel = page.getByRole('region', { name: 'Add providers' })
  const search = panel.getByRole('searchbox', { name: 'Search providers' })
  await addProvider.click()
  await search.fill('aj')
  await panel.getByRole('checkbox', { name: 'AJ Bell' }).check()
  await search.fill('aviva')
  await panel.getByRole('checkbox', { name: 'Aviva' }).check()
  await panel.getByRole('button', { name: 'Add', exact: true }).click()
  await expect(page.getByText('2 of 6 ready')).toBeVisible()
  await expect(panel).toBeHidden()

  // Reopened, the panel no longer offers them, while a provider not yet added is still there.
  await addProvider.click()
  await expect(panel.getByRole('checkbox', { name: 'Hargreaves Lansdown' })).toBeVisible()
  await expect(panel.getByRole('checkbox', { name: 'AJ Bell' })).toHaveCount(0)
  await expect(panel.getByRole('checkbox', { name: 'Aviva' })).toHaveCount(0)
  await addProvider.click()

  await page.getByRole('button', { name: 'Remove Aviva', exact: true }).click()
  await expect(page.getByText('2 of 5 ready')).toBeVisible()
  await expect(rows.getByRole('cell', { name: 'Aviva', exact: true })).toHaveCount(0)
})
