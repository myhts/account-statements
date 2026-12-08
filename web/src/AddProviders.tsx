import { type FormEvent, useId, useState } from 'react'
import { useProviders } from './api.ts'
import ProblemAlert from './ProblemAlert.tsx'

type Props = {
  id: string
  pending: boolean
  onAdd: (providerIds: number[]) => void
}

/**
 * Plain markup, shown inline: no dialog and no library. It reads the providers only while it is
 * shown, and the search narrows their names in the browser.
 */
function AddProviders({ id, pending, onAdd }: Props) {
  const { data: providers, error, isPending, isError } = useProviders()
  const [search, setSearch] = useState('')
  const [picked, setPicked] = useState<ReadonlySet<number>>(new Set())
  const headingId = useId()
  const searchId = useId()

  const searchText = search.trim().toLowerCase()
  const shown = providers?.filter((provider) => provider.name.toLowerCase().includes(searchText))

  function toggle(providerId: number) {
    const next = new Set(picked)
    if (!next.delete(providerId)) {
      next.add(providerId)
    }
    setPicked(next)
  }

  function add(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    // In the list's order, whatever the search shows now: a pick it hides stays picked.
    onAdd(providers?.filter((provider) => picked.has(provider.id)).map((provider) => provider.id) ?? [])
  }

  return (
    <section id={id} className="panel" aria-labelledby={headingId}>
      <h2 id={headingId}>Add providers</h2>
      {isPending && <p>Loading the providers…</p>}
      {isError && (
        <ProblemAlert title="Could not load the providers." error={error} />
      )}
      {providers?.length === 0 && <p>Every known provider is already added.</p>}
      {providers && providers.length > 0 && (
        <form onSubmit={add}>
          <label htmlFor={searchId}>Search providers</label>
          <input
            id={searchId}
            type="search"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
          {shown?.length === 0 && <p>No providers match this search.</p>}
          <ul className="picks" aria-label="Providers">
            {shown?.map((provider) => (
              <li key={provider.id}>
                <label>
                  <input
                    type="checkbox"
                    checked={picked.has(provider.id)}
                    onChange={() => toggle(provider.id)}
                  />
                  {provider.name}
                </label>
              </li>
            ))}
          </ul>
          <button type="submit" className="btn" disabled={picked.size === 0 || pending}>
            Add
          </button>
        </form>
      )}
    </section>
  )
}

export default AddProviders
