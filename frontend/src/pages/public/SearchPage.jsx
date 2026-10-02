import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { errorMessage, fieldErrors } from '../../api/client.js'
import { fetchMeta, searchVehicles } from '../../api/vehicles.js'
import { todayIso } from '../../utils/format.js'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import FormField from '../../components/FormField.jsx'
import Pagination from '../../components/Pagination.jsx'
import Spinner from '../../components/Spinner.jsx'
import VehicleCard from '../../components/VehicleCard.jsx'

const FILTER_KEYS = ['type', 'city', 'minPrice', 'maxPrice', 'startDate', 'endDate']

function filtersFrom(searchParams) {
  return Object.fromEntries(FILTER_KEYS.map((key) => [key, searchParams.get(key) || '']))
}

export default function SearchPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const [meta, setMeta] = useState(null)
  const [loaded, setLoaded] = useState({ key: null, result: null, error: '', errors: {} })
  const [showFilters, setShowFilters] = useState(false)

  const queryString = searchParams.toString()

  useEffect(() => {
    fetchMeta().then(setMeta).catch(() => {})
  }, [])

  useEffect(() => {
    const params = Object.fromEntries(new URLSearchParams(queryString))
    searchVehicles({ size: 12, ...params })
      .then((result) => setLoaded({ key: queryString, result, error: '', errors: {} }))
      .catch((err) =>
        setLoaded({ key: queryString, result: null, error: errorMessage(err), errors: fieldErrors(err) }),
      )
  }, [queryString])

  const loading = loaded.key !== queryString
  const { result, error, errors } = loading ? { result: null, error: '', errors: {} } : loaded

  const updateParams = (changes) => {
    const next = new URLSearchParams(searchParams)
    Object.entries(changes).forEach(([key, value]) => {
      if (value === '' || value === null || value === undefined) next.delete(key)
      else next.set(key, value)
    })
    if (!('page' in changes)) next.delete('page')
    setSearchParams(next)
  }

  const reset = () => setSearchParams(new URLSearchParams())

  const goToPage = (page) => {
    updateParams({ page: page === 0 ? '' : String(page) })
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const activeCount = FILTER_KEYS.filter((key) => searchParams.get(key)).length
  const dates =
    searchParams.get('startDate') && searchParams.get('endDate')
      ? new URLSearchParams({ startDate: searchParams.get('startDate'), endDate: searchParams.get('endDate') }).toString()
      : ''

  return (
    <div className="container page">
      <div className="page-header">
        <div>
          <h1>Browse equipment</h1>
          <p className="muted">Find construction vehicles available for rent across Saudi Arabia.</p>
        </div>
        <div className="row">
          <button className="btn btn-secondary filters-toggle" onClick={() => setShowFilters(!showFilters)}>
            Filters{activeCount > 0 ? ` (${activeCount})` : ''}
          </button>
          <label className="sr-only" htmlFor="sort">
            Sort by
          </label>
          <select id="sort" className="input sort-select" value={searchParams.get('sort') || 'NEWEST'}
            onChange={(e) => updateParams({ sort: e.target.value === 'NEWEST' ? '' : e.target.value })}>
            <option value="NEWEST">Newest first</option>
            <option value="PRICE_ASC">Price: low to high</option>
            <option value="PRICE_DESC">Price: high to low</option>
          </select>
        </div>
      </div>

      <div className="search-layout">
        <FiltersPanel
          key={queryString}
          initial={filtersFrom(searchParams)}
          meta={meta}
          errors={errors}
          open={showFilters}
          activeCount={activeCount}
          onApply={(draft) => {
            updateParams(draft)
            setShowFilters(false)
          }}
          onReset={reset}
        />

        <section>
          <Alert>{error}</Alert>
          {loading && <Spinner />}
          {result && (
            <>
              <p className="muted results-count">
                {result.approximate
                  ? `${result.totalElements.toLocaleString('en-US')}+ vehicles found`
                  : result.totalElements === 1
                    ? '1 vehicle found'
                    : `${result.totalElements} vehicles found`}
              </p>
              {result.content.length === 0 ? (
                <EmptyState
                  title="No vehicles match your filters"
                  action={
                    <button className="btn btn-secondary" onClick={reset}>
                      Clear filters
                    </button>
                  }
                >
                  Try different dates, a different city, type or price range.
                </EmptyState>
              ) : (
                <div className="grid grid-3 results-grid">
                  {result.content.map((vehicle) => (
                    <VehicleCard key={vehicle.id} vehicle={vehicle} dates={dates} />
                  ))}
                </div>
              )}
              <Pagination page={result.page} totalPages={result.totalPages} hasNext={result.hasNext}
                approximate={result.approximate} onChange={goToPage} />
            </>
          )}
        </section>
      </div>
    </div>
  )
}

function FiltersPanel({ initial, meta, errors, open, activeCount, onApply, onReset }) {
  const [draft, setDraft] = useState(initial)

  const change = (e) => {
    const next = { ...draft, [e.target.name]: e.target.value }
    setDraft(next)
    if (e.target.tagName === 'SELECT') onApply(next)
  }

  const submit = (e) => {
    e.preventDefault()
    onApply(draft)
  }

  return (
    <aside className={open ? 'card filters open' : 'card filters'}>
      <form onSubmit={submit} className="card-body">
        <h3>Filters</h3>
        <FormField as="select" label="Vehicle type" name="type" value={draft.type} onChange={change} error={errors.type}>
          <option value="">All types</option>
          {meta?.vehicleTypes.map((t) => (
            <option key={t.value} value={t.value}>
              {t.label}
            </option>
          ))}
        </FormField>
        <FormField as="select" label="City" name="city" value={draft.city} onChange={change} error={errors.city}>
          <option value="">All cities</option>
          {meta?.cities.map((c) => (
            <option key={c.value} value={c.value}>
              {c.label}
            </option>
          ))}
        </FormField>
        <div className="field">
          <label htmlFor="field-startDate">Available dates</label>
          <div className="date-pair">
            <input id="field-startDate" name="startDate" type="date" className={errors.startDate ? 'input has-error' : 'input'}
              min={todayIso()} value={draft.startDate} onChange={change} aria-label="Start date" />
            <input id="field-endDate" name="endDate" type="date" className={errors.endDate ? 'input has-error' : 'input'}
              min={draft.startDate || todayIso()} value={draft.endDate} onChange={change} aria-label="End date" />
          </div>
          {(errors.startDate || errors.endDate) && <span className="field-error">{errors.startDate || errors.endDate}</span>}
        </div>
        <div className="field">
          <label htmlFor="field-minPrice">Price per day (SAR)</label>
          <div className="price-range">
            <input id="field-minPrice" name="minPrice" type="number" min="0" placeholder="Min" className="input"
              value={draft.minPrice} onChange={change} />
            <span className="muted">to</span>
            <input id="field-maxPrice" name="maxPrice" type="number" min="0" placeholder="Max" className="input"
              value={draft.maxPrice} onChange={change} aria-label="Maximum price" />
          </div>
          {(errors.minPrice || errors.maxPrice) && <span className="field-error">{errors.minPrice || errors.maxPrice}</span>}
        </div>
        <button className="btn btn-primary btn-block">Apply filters</button>
        {activeCount > 0 && (
          <button type="button" className="btn btn-ghost btn-block" onClick={onReset} style={{ marginTop: 8 }}>
            Clear all
          </button>
        )}
      </form>
    </aside>
  )
}
