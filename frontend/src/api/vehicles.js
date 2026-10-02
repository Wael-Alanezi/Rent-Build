import client from './client.js'

export function photoUrl(photoId) {
  return `${client.defaults.baseURL}/photos/${photoId}`
}

let metaPromise = null

export function fetchMeta() {
  if (!metaPromise) {
    metaPromise = client.get('/meta').then((res) => res.data).catch((err) => {
      metaPromise = null
      throw err
    })
  }
  return metaPromise
}

export async function listMyVehicles() {
  return (await client.get('/owner/vehicles')).data
}

export async function getMyVehicle(id) {
  return (await client.get(`/owner/vehicles/${id}`)).data
}

export async function createVehicle(body) {
  return (await client.post('/owner/vehicles', body)).data
}

export async function updateVehicle(id, body) {
  return (await client.put(`/owner/vehicles/${id}`, body)).data
}

export async function setAvailability(id, status) {
  return (await client.patch(`/owner/vehicles/${id}/availability`, { status })).data
}

export async function deleteVehicle(id) {
  await client.delete(`/owner/vehicles/${id}`)
}

export async function uploadPhotos(id, files) {
  const form = new FormData()
  files.forEach((file) => form.append('files', file))
  return (await client.post(`/owner/vehicles/${id}/photos`, form)).data
}

export async function deletePhoto(id, photoId) {
  return (await client.delete(`/owner/vehicles/${id}/photos/${photoId}`)).data
}

export async function searchVehicles(params) {
  return (await client.get('/vehicles', { params })).data
}

export async function getVehicle(id) {
  return (await client.get(`/vehicles/${id}`)).data
}

export async function compareVehicles(ids) {
  return (await client.get('/vehicles/compare', { params: { ids: ids.join(',') } })).data
}
