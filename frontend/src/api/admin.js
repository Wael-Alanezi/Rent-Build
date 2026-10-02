import client from './client.js'

export async function adminList(resource, params) {
  return (await client.get(`/admin/${resource}`, { params })).data
}

export async function adminSetUserActive(id, active) {
  return (await client.patch(`/admin/users/${id}/${active ? 'activate' : 'deactivate'}`)).data
}

export async function adminSetVehicleActive(id, active) {
  return (await client.patch(`/admin/vehicles/${id}/${active ? 'activate' : 'deactivate'}`)).data
}
