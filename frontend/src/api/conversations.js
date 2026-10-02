import client from './client.js'

export async function listConversations() {
  return (await client.get('/conversations')).data
}

export async function startConversation(vehicleId) {
  return (await client.post('/conversations', { vehicleId })).data
}

export async function listMessages(conversationId) {
  return (await client.get(`/conversations/${conversationId}/messages`)).data
}

export async function sendMessage(conversationId, content) {
  return (await client.post(`/conversations/${conversationId}/messages`, { content })).data
}

export async function fetchSummary() {
  return (await client.get('/summary')).data
}
