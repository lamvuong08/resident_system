import React, { useEffect, useRef, useState } from 'react'
import {
  CloseOutlined,
  MessageOutlined,
  PlusOutlined,
  RobotOutlined,
  SendOutlined,
} from '@ant-design/icons'
import { extractApiError } from '../../utils/api'
import { downloadAdminExport, sendAdminChat } from '../../utils/adminChatApi'
import type { AdminChatAction, AdminChatMessage } from '../../types/adminChat'
import '../../styles/chat.css'
import '../../styles/adminChat.css'

const SUGGESTIONS = [
  'Căn hộ nào chưa thanh toán tháng này?',
  'Tòa A1 tầng 3 chưa thanh toán tháng trước',
  'Căn A1-0101 còn nợ tháng này không?',
]

const MAX_INPUT_HEIGHT = 120
const newId = () => `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`

const AdminChatWidget: React.FC = () => {
  const [open, setOpen] = useState(false)
  const [messages, setMessages] = useState<AdminChatMessage[]>([])
  const [sending, setSending] = useState(false)
  const [draft, setDraft] = useState('')
  const [downloading, setDownloading] = useState<string | null>(null)
  const [notice, setNotice] = useState<Record<string, string>>({})
  const listRef = useRef<HTMLDivElement>(null)
  const inputRef = useRef<HTMLTextAreaElement>(null)
  const launcherRef = useRef<HTMLButtonElement>(null)
  const sendingRef = useRef(false)

  useEffect(() => {
    const el = listRef.current
    if (open && el) el.scrollTop = el.scrollHeight
  }, [open, messages, sending])

  useEffect(() => {
    if (open) inputRef.current?.focus()
  }, [open])

  const closePanel = () => {
    setOpen(false)
    launcherRef.current?.focus()
  }

  const resizeInput = () => {
    const el = inputRef.current
    if (!el) return
    el.style.height = 'auto'
    el.style.height = `${Math.min(el.scrollHeight, MAX_INPUT_HEIGHT)}px`
  }

  const request = async (userMessage: AdminChatMessage) => {
    sendingRef.current = true
    setSending(true)
    try {
      const res = await sendAdminChat(userMessage.content)
      setMessages((prev) => [
        ...prev,
        { id: newId(), role: 'assistant', content: res.reply, actions: res.actions },
      ])
    } catch (err) {
      const error = extractApiError(err, 'Không gửi được tin nhắn. Vui lòng thử lại.')
      setMessages((prev) =>
        prev.map((m) => (m.id === userMessage.id ? { ...m, status: 'error', error } : m)),
      )
    } finally {
      sendingRef.current = false
      setSending(false)
    }
  }

  const submit = (text: string) => {
    const content = text.trim()
    if (!content || sendingRef.current) return
    const userMessage: AdminChatMessage = { id: newId(), role: 'user', content, status: 'sent' }
    setMessages((prev) => [...prev, userMessage])
    setDraft('')
    requestAnimationFrame(resizeInput)
    void request(userMessage)
  }

  const retry = (id: string) => {
    if (sendingRef.current) return
    const target = messages.find((m) => m.id === id)
    if (!target) return
    const fresh: AdminChatMessage = { ...target, status: 'sent', error: undefined }
    setMessages((prev) => prev.map((m) => (m.id === id ? fresh : m)))
    void request(fresh)
  }

  const download = async (action: AdminChatAction) => {
    const key = `${action.token}:${action.format}`
    if (downloading) return
    setDownloading(key)
    setNotice((n) => ({ ...n, [key]: '' }))
    try {
      await downloadAdminExport(action)
      setNotice((n) => ({ ...n, [key]: `Đã tải ${action.filename}` }))
    } catch (err) {
      setNotice((n) => ({ ...n, [key]: extractApiError(err, 'Không tạo được file. Vui lòng thử lại.') }))
    } finally {
      setDownloading(null)
    }
  }

  const reset = () => {
    if (sendingRef.current) return
    setMessages([])
    setNotice({})
  }

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault()
      submit(draft)
    }
  }

  const canSend = draft.trim().length > 0 && !sending

  return (
    <div className="chat-widget">
      {open && (
        <section
          className="chat-panel"
          role="dialog"
          aria-label="Trợ lý quản lý"
          onKeyDown={(e) => {
            if (e.key === 'Escape') closePanel()
          }}
        >
          <header className="chat-panel__header">
            <span className="chat-panel__avatar" aria-hidden="true">
              <RobotOutlined />
            </span>
            <div className="chat-panel__title">
              <strong>Trợ lý quản lý</strong>
              <span>Tra cứu công nợ, xuất Excel/CSV</span>
            </div>
            <button
              type="button"
              className="chat-panel__icon-btn"
              onClick={reset}
              disabled={messages.length === 0 || sending}
              title="Cuộc trò chuyện mới"
              aria-label="Bắt đầu cuộc trò chuyện mới"
            >
              <PlusOutlined />
            </button>
            <button
              type="button"
              className="chat-panel__icon-btn"
              onClick={closePanel}
              title="Đóng"
              aria-label="Đóng trợ lý"
            >
              <CloseOutlined />
            </button>
          </header>

          <div className="chat-panel__body" ref={listRef} role="log" aria-live="polite">
            {messages.length === 0 ? (
              <div className="chat-empty">
                <p className="chat-empty__text">
                  Xin chào! Bạn muốn tra cứu căn hộ chưa thanh toán theo tháng, tòa, tầng hay căn hộ nào?
                </p>
                <div className="chat-empty__chips">
                  {SUGGESTIONS.map((s) => (
                    <button key={s} type="button" className="chat-chip" onClick={() => submit(s)}>
                      {s}
                    </button>
                  ))}
                </div>
              </div>
            ) : (
              messages.map((m) => (
                <div key={m.id} className={`chat-row chat-row--${m.role}`}>
                  <div className={`chat-bubble chat-bubble--${m.role}`}>
                    {m.content}
                    {m.actions && m.actions.length > 0 && (
                      <>
                        <div className="chat-actions">
                          {m.actions.map((a) => {
                            const key = `${a.token}:${a.format}`
                            return (
                              <button
                                key={key}
                                type="button"
                                className="chat-action-btn"
                                disabled={downloading !== null}
                                onClick={() => void download(a)}
                              >
                                {downloading === key ? 'Đang tạo file...' : a.label}
                              </button>
                            )
                          })}
                        </div>
                        {m.actions.map((a) => {
                          const note = notice[`${a.token}:${a.format}`]
                          return note ? (
                            <div key={`n-${a.format}`} className="chat-action-note">
                              {note}
                            </div>
                          ) : null
                        })}
                      </>
                    )}
                  </div>
                  {m.status === 'error' && (
                    <div className="chat-error" role="alert">
                      <span>{m.error}</span>
                      <button type="button" onClick={() => retry(m.id)} disabled={sending}>
                        Gửi lại
                      </button>
                    </div>
                  )}
                </div>
              ))
            )}
            {sending && (
              <div className="chat-row chat-row--assistant">
                <div className="chat-bubble chat-bubble--assistant chat-typing" aria-label="Trợ lý đang trả lời">
                  <span />
                  <span />
                  <span />
                </div>
              </div>
            )}
          </div>

          <form
            className="chat-composer"
            onSubmit={(e) => {
              e.preventDefault()
              submit(draft)
            }}
          >
            <textarea
              ref={inputRef}
              className="chat-composer__input"
              rows={1}
              value={draft}
              placeholder="Nhập yêu cầu của bạn"
              aria-label="Nội dung tin nhắn"
              maxLength={1000}
              onChange={(e) => {
                setDraft(e.target.value)
                resizeInput()
              }}
              onKeyDown={handleKeyDown}
            />
            <button type="submit" className="chat-composer__send" disabled={!canSend} aria-label="Gửi tin nhắn">
              <SendOutlined />
            </button>
          </form>
        </section>
      )}

      <button
        ref={launcherRef}
        type="button"
        className="chat-launcher"
        onClick={() => (open ? closePanel() : setOpen(true))}
        aria-expanded={open}
        aria-label={open ? 'Đóng trợ lý' : 'Mở trợ lý quản lý'}
        title={open ? 'Đóng trợ lý' : 'Hỏi trợ lý'}
      >
        {open ? <CloseOutlined /> : <MessageOutlined />}
      </button>
    </div>
  )
}

export default AdminChatWidget
