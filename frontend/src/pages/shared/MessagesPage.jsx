import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'
import { errorMessage, fieldErrors } from '../../api/client.js'
import { listConversations, listMessages, sendMessage } from '../../api/conversations.js'
import { formatDateTime } from '../../utils/format.js'
import Alert from '../../components/Alert.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import VehicleImage from '../../components/VehicleImage.jsx'

export default function MessagesPage() {
  const { conversationId } = useParams()
  const [conversations, setConversations] = useState(null)
  const [error, setError] = useState('')

  const refreshList = useCallback(
    () =>
      listConversations()
        .then(setConversations)
        .catch((err) => setError(errorMessage(err))),
    [],
  )

  useEffect(() => {
    refreshList()
    const timer = setInterval(refreshList, 15000)
    return () => clearInterval(timer)
  }, [refreshList, conversationId])

  const selected = conversations?.find((c) => String(c.id) === conversationId)

  return (
    <div className="container page">
      <div className="page-header">
        <div>
          <h1>Messages</h1>
          <p className="muted">Ask questions before booking and agree on the details.</p>
        </div>
      </div>
      <Alert>{error}</Alert>
      <div className={conversationId ? 'inbox has-thread' : 'inbox'}>
        <aside className="card inbox-list">
          {conversations && conversations.length === 0 && (
            <div className="empty-state small">
              <p>No conversations yet.</p>
              <p>Open a vehicle and choose “Message owner” to start one.</p>
            </div>
          )}
          {conversations?.map((c) => (
            <Link key={c.id} to={`/messages/${c.id}`}
              className={String(c.id) === conversationId ? 'inbox-item active' : 'inbox-item'}>
              <VehicleImage photoId={c.vehicle.photoId} alt="" className="inbox-thumb" />
              <div className="inbox-item-text">
                <div className="row row-between">
                  <strong>{c.otherParty.name}</strong>
                  {c.unreadCount > 0 && <span className="count-badge">{c.unreadCount}</span>}
                </div>
                <span className="small muted">{c.vehicle.model}</span>
                <span className="small inbox-preview">{c.lastMessage || 'No messages yet'}</span>
              </div>
            </Link>
          ))}
        </aside>
        <section className="card inbox-thread">
          {conversationId ? (
            <Thread key={conversationId} conversationId={conversationId} conversation={selected} onSent={refreshList} />
          ) : (
            <EmptyState title="Select a conversation">Pick a conversation on the left to read and reply.</EmptyState>
          )}
        </section>
      </div>
    </div>
  )
}

function Thread({ conversationId, conversation, onSent }) {
  const [messages, setMessages] = useState(null)
  const [draft, setDraft] = useState('')
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)
  const bottomRef = useRef(null)
  const lastId = messages?.length ? messages[messages.length - 1].id : null

  useEffect(() => {
    const load = () =>
      listMessages(conversationId)
        .then(setMessages)
        .catch((err) => setError(errorMessage(err)))
    load()
    const timer = setInterval(load, 5000)
    return () => clearInterval(timer)
  }, [conversationId])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ block: 'end' })
  }, [lastId])

  const submit = async (e) => {
    e.preventDefault()
    setSending(true)
    setError('')
    try {
      const message = await sendMessage(conversationId, draft)
      setMessages((list) => [...(list || []), message])
      setDraft('')
      onSent()
    } catch (err) {
      setError(fieldErrors(err).content || errorMessage(err))
    } finally {
      setSending(false)
    }
  }

  return (
    <div className="thread">
      <div className="thread-head">
        <Link to="/messages" className="thread-back small">
          ← All conversations
        </Link>
        {conversation && (
          <div>
            <strong>{conversation.otherParty.name}</strong>
            <span className="muted small">
              {' '}
              about <Link to={`/vehicles/${conversation.vehicle.id}`}>{conversation.vehicle.model}</Link>
            </span>
          </div>
        )}
      </div>
      <div className="thread-body" aria-live="polite">
        {messages?.length === 0 && <p className="muted small center">Say hello and ask your question.</p>}
        {messages?.map((m) => (
          <div key={m.id} className={m.mine ? 'bubble mine' : 'bubble'}>
            <p>{m.content}</p>
            <span className="bubble-meta">{formatDateTime(m.sentAt)}</span>
          </div>
        ))}
        <div ref={bottomRef} />
      </div>
      <form className="thread-form" onSubmit={submit}>
        {error && <p className="field-error">{error}</p>}
        <div className="row">
          <label className="sr-only" htmlFor="message">
            Message
          </label>
          <textarea id="message" className="input thread-input" rows={2} maxLength={2000} placeholder="Write a message"
            value={draft} onChange={(e) => setDraft(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && !e.shiftKey) submit(e)
            }} />
          <button className="btn btn-primary" disabled={sending || !draft.trim()}>
            Send
          </button>
        </div>
      </form>
    </div>
  )
}
