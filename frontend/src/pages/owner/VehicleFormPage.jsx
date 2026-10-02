import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router'
import { errorMessage, fieldErrors } from '../../api/client.js'
import {
  createVehicle,
  deletePhoto,
  fetchMeta,
  getMyVehicle,
  photoUrl,
  updateVehicle,
  uploadPhotos,
} from '../../api/vehicles.js'
import Alert from '../../components/Alert.jsx'
import FormField from '../../components/FormField.jsx'
import Spinner from '../../components/Spinner.jsx'

const MAX_PHOTOS = 6
const MAX_BYTES = 2 * 1024 * 1024
const ALLOWED = ['image/jpeg', 'image/png', 'image/webp']

const EMPTY = {
  type: '',
  model: '',
  description: '',
  pricePerDay: '',
  city: '',
  area: '',
  manufactureYear: '',
  capacity: '',
  minRentalDays: '1',
}

function toForm(vehicle) {
  return {
    type: vehicle.type,
    model: vehicle.model,
    description: vehicle.description,
    pricePerDay: String(vehicle.pricePerDay),
    city: vehicle.city,
    area: vehicle.area,
    manufactureYear: String(vehicle.manufactureYear),
    capacity: vehicle.capacity || '',
    minRentalDays: String(vehicle.minRentalDays),
  }
}

function toBody(form) {
  return {
    ...form,
    type: form.type || null,
    city: form.city || null,
    pricePerDay: form.pricePerDay === '' ? null : Number(form.pricePerDay),
    manufactureYear: form.manufactureYear === '' ? null : Number(form.manufactureYear),
    minRentalDays: form.minRentalDays === '' ? null : Number(form.minRentalDays),
  }
}

function checkFiles(files, existingCount) {
  if (existingCount + files.length > MAX_PHOTOS) return `A vehicle can have at most ${MAX_PHOTOS} photos`
  if (files.some((f) => !ALLOWED.includes(f.type))) return 'Only JPG, PNG or WEBP images are allowed'
  if (files.some((f) => f.size > MAX_BYTES)) return 'Each photo must be 2 MB or smaller'
  return ''
}

export default function VehicleFormPage() {
  const { id } = useParams()
  const editing = Boolean(id)
  const navigate = useNavigate()
  const location = useLocation()
  const [meta, setMeta] = useState(null)
  const [form, setForm] = useState(EMPTY)
  const [vehicle, setVehicle] = useState(null)
  const [pending, setPending] = useState([])
  const [errors, setErrors] = useState({})
  const [error, setError] = useState('')
  const [photoError, setPhotoError] = useState(location.state?.photoError || '')
  const [saving, setSaving] = useState(false)
  const [uploading, setUploading] = useState(false)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const loads = [fetchMeta().then(setMeta)]
    if (editing) {
      loads.push(
        getMyVehicle(id).then((v) => {
          setVehicle(v)
          setForm(toForm(v))
        }),
      )
    }
    Promise.all(loads)
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false))
  }, [id, editing])

  useEffect(() => () => pending.forEach((p) => URL.revokeObjectURL(p.preview)), [pending])

  const change = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value })
    if (errors[e.target.name]) setErrors({ ...errors, [e.target.name]: undefined })
  }

  const addPendingFiles = (e) => {
    const files = Array.from(e.target.files)
    e.target.value = ''
    const problem = checkFiles(files, pending.length)
    setPhotoError(problem)
    if (problem) return
    setPending([...pending, ...files.map((file) => ({ file, preview: URL.createObjectURL(file) }))])
  }

  const removePending = (index) => {
    URL.revokeObjectURL(pending[index].preview)
    setPending(pending.filter((_, i) => i !== index))
  }

  const uploadNow = async (e) => {
    const files = Array.from(e.target.files)
    e.target.value = ''
    const problem = checkFiles(files, vehicle.photoIds.length)
    setPhotoError(problem)
    if (problem) return
    setUploading(true)
    try {
      setVehicle(await uploadPhotos(vehicle.id, files))
    } catch (err) {
      setPhotoError(errorMessage(err))
    } finally {
      setUploading(false)
    }
  }

  const removeUploaded = async (photoId) => {
    setUploading(true)
    setPhotoError('')
    try {
      setVehicle(await deletePhoto(vehicle.id, photoId))
    } catch (err) {
      setPhotoError(errorMessage(err))
    } finally {
      setUploading(false)
    }
  }

  const submit = async (e) => {
    e.preventDefault()
    setSaving(true)
    setError('')
    setErrors({})
    try {
      if (editing) {
        await updateVehicle(id, toBody(form))
      } else {
        const created = await createVehicle(toBody(form))
        if (pending.length > 0) {
          try {
            await uploadPhotos(created.id, pending.map((p) => p.file))
          } catch (err) {
            navigate(`/owner/vehicles/${created.id}/edit`, {
              replace: true,
              state: { photoError: `Listing saved, but photos failed: ${errorMessage(err)}` },
            })
            return
          }
        }
      }
      navigate('/owner')
    } catch (err) {
      setError(errorMessage(err))
      setErrors(fieldErrors(err))
      window.scrollTo({ top: 0, behavior: 'smooth' })
    } finally {
      setSaving(false)
    }
  }

  if (loading) return <Spinner />

  return (
    <div className="container page narrow">
      <div className="page-header">
        <div>
          <Link to="/owner" className="small">
            ← Back to my equipment
          </Link>
          <h1>{editing ? 'Edit listing' : 'List a vehicle'}</h1>
          <p className="muted">
            {editing ? 'Update details, price and photos.' : 'Renters see these details when they search.'}
          </p>
        </div>
      </div>

      <Alert>{error}</Alert>

      <form onSubmit={submit} noValidate className="stack">
        <section className="card card-body">
          <h3>Vehicle details</h3>
          <div className="form-grid">
            <FormField as="select" label="Type" name="type" value={form.type} onChange={change} error={errors.type}>
              <option value="">Choose a type</option>
              {meta?.vehicleTypes.map((t) => (
                <option key={t.value} value={t.value}>
                  {t.label}
                </option>
              ))}
            </FormField>
            <FormField label="Make and model" name="model" placeholder="e.g. Caterpillar 320 GC" value={form.model}
              onChange={change} error={errors.model} />
            <FormField label="Manufacture year" name="manufactureYear" type="number" min="1980" max="2030"
              value={form.manufactureYear} onChange={change} error={errors.manufactureYear} />
            <FormField label="Capacity (optional)" name="capacity" placeholder="e.g. 20 t operating weight"
              value={form.capacity} onChange={change} error={errors.capacity} />
          </div>
          <FormField as="textarea" label="Description" name="description" value={form.description} onChange={change}
            error={errors.description} hint="Condition, attachments, operator availability and anything renters should know" />
        </section>

        <section className="card card-body">
          <h3>Location and pricing</h3>
          <div className="form-grid">
            <FormField as="select" label="City" name="city" value={form.city} onChange={change} error={errors.city}>
              <option value="">Choose a city</option>
              {meta?.cities.map((c) => (
                <option key={c.value} value={c.value}>
                  {c.label}
                </option>
              ))}
            </FormField>
            <FormField label="Area / district" name="area" placeholder="e.g. Al Malqa" value={form.area}
              onChange={change} error={errors.area} />
            <FormField label="Price per day (SAR)" name="pricePerDay" type="number" min="50" step="0.01"
              value={form.pricePerDay} onChange={change} error={errors.pricePerDay} />
            <FormField label="Minimum rental (days)" name="minRentalDays" type="number" min="1" max="365"
              value={form.minRentalDays} onChange={change} error={errors.minRentalDays} />
          </div>
        </section>

        <section className="card card-body">
          <div className="row row-between">
            <h3>Photos</h3>
            <span className="muted small">Up to 6 photos · JPG, PNG or WEBP · 2 MB each</span>
          </div>
          <Alert>{photoError}</Alert>
          <div className="photo-grid">
            {editing &&
              vehicle?.photoIds.map((photoId) => (
                <div key={photoId} className="photo-tile">
                  <img src={photoUrl(photoId)} alt="Vehicle" />
                  <button type="button" className="photo-remove" disabled={uploading} onClick={() => removeUploaded(photoId)}
                    aria-label="Remove photo">
                    ×
                  </button>
                </div>
              ))}
            {!editing &&
              pending.map((p, index) => (
                <div key={p.preview} className="photo-tile">
                  <img src={p.preview} alt="Selected" />
                  <button type="button" className="photo-remove" onClick={() => removePending(index)} aria-label="Remove photo">
                    ×
                  </button>
                </div>
              ))}
            <label className="photo-add">
              <input type="file" accept="image/jpeg,image/png,image/webp" multiple disabled={uploading}
                onChange={editing ? uploadNow : addPendingFiles} />
              <span>{uploading ? 'Uploading...' : '+ Add photos'}</span>
            </label>
          </div>
        </section>

        <div className="row form-actions">
          <button className="btn btn-primary" disabled={saving}>
            {saving ? 'Saving...' : editing ? 'Save changes' : 'Publish listing'}
          </button>
          <Link to="/owner" className="btn btn-secondary">
            Cancel
          </Link>
        </div>
      </form>
    </div>
  )
}
