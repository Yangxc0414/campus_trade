import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { request } from '../api/client'
import FeedbackNotice from '../components/FeedbackNotice'
import { useAuth } from '../context/auth-context'
import { formatDate, formatPrice, sessionStatusLabel, statusClass } from '../lib/format'

export default function ProfilePage() {
  const navigate = useNavigate()
  const { user, updateUser, logout } = useAuth()
  const [profileForm, setProfileForm] = useState({
    email: '',
    phone: '',
  })
  const [passwordForm, setPasswordForm] = useState({
    oldPassword: '',
    newPassword: '',
  })
  const [tradeSummary, setTradeSummary] = useState(null)
  const [sessions, setSessions] = useState([])
  const [profileFeedback, setProfileFeedback] = useState({ type: '', text: '' })
  const [passwordFeedback, setPasswordFeedback] = useState({ type: '', text: '' })
  const [savingProfile, setSavingProfile] = useState(false)
  const [savingPassword, setSavingPassword] = useState(false)
  const currentSessionCount = sessions.filter((session) => session.currentSession).length
  const activeSessionCount = sessions.filter((session) => session.status === 'ACTIVE').length

  useEffect(() => {
    setProfileForm({
      email: user?.email ?? '',
      phone: user?.phone ?? '',
    })
  }, [user])

  useEffect(() => {
    let active = true

    async function loadProfileData() {
      try {
        const [summary, sessionData] = await Promise.all([request('/users/me/trade-summary'), request('/users/me/sessions')])
        if (active) {
          setTradeSummary(summary)
          setSessions(sessionData)
        }
      } catch {
        if (active) {
          setTradeSummary(null)
          setSessions([])
        }
      }
    }

    loadProfileData()

    return () => {
      active = false
    }
  }, [])

  const handleProfileSubmit = async (event) => {
    event.preventDefault()
    setSavingProfile(true)
    setProfileFeedback({ type: '', text: '' })

    try {
      const response = await request('/users/me', {
        method: 'PUT',
        body: profileForm,
      })
      updateUser(response)
      setProfileFeedback({ type: 'success', text: '个人信息已更新' })
    } catch (error) {
      setProfileFeedback({ type: 'danger', text: error.message })
    } finally {
      setSavingProfile(false)
    }
  }

  const handlePasswordSubmit = async (event) => {
    event.preventDefault()
    setSavingPassword(true)
    setPasswordFeedback({ type: '', text: '' })

    try {
      await request('/users/me/password', {
        method: 'PUT',
        body: passwordForm,
      })
      setPasswordForm({
        oldPassword: '',
        newPassword: '',
      })
      setPasswordFeedback({ type: 'success', text: '密码已修改，正在重新登录...' })
      await logout({ remote: false })
      navigate('/auth?redirect=/profile', { replace: true })
    } catch (error) {
      setPasswordFeedback({ type: 'danger', text: error.message })
    } finally {
      setSavingPassword(false)
    }
  }

  return (
    <section className="page-stack">
      <section className="profile-layout">
        <div className="panel profile-summary">
          <p className="eyebrow">账户信息</p>
          <h1>{user?.username}</h1>
          <p className="panel-copy">账户资料、密码安全、交易摘要和登录会话都直接关联数据库中的当前用户记录。</p>
          <div className="summary-list">
            <div>
              <span>角色</span>
              <strong>{user?.role === 'ADMIN' ? '管理员' : '普通用户'}</strong>
            </div>
            <div>
              <span>注册时间</span>
              <strong>{formatDate(user?.registerTime)}</strong>
            </div>
            <div>
              <span>卖家评分</span>
              <strong>{user?.rating?.toFixed?.(1) ?? '0.0'}</strong>
            </div>
            <div>
              <span>联系电话</span>
              <strong>{user?.phone || '未填写'}</strong>
            </div>
          </div>
          <div className="summary-strip">
            <span>会话记录 {sessions.length}</span>
            <span>当前会话 {currentSessionCount}</span>
            <span>有效会话 {activeSessionCount}</span>
          </div>
        </div>

        <div className="panel profile-summary">
          <p className="eyebrow">交易摘要</p>
          <h2>我的交易数据</h2>
          <p className="panel-copy">交易金额、发布数量、买家订单和卖家订单统计都由后台基于 Oracle 11g 实时汇总。</p>
          <div className="summary-list">
            <div>
              <span>交易总额</span>
              <strong>{formatPrice(tradeSummary?.totalTradeAmount)}</strong>
            </div>
            <div>
              <span>购买订单</span>
              <strong>{tradeSummary?.buyerOrderCount ?? 0}</strong>
            </div>
            <div>
              <span>完成订单</span>
              <strong>{tradeSummary?.completedOrderCount ?? 0}</strong>
            </div>
            <div>
              <span>卖出相关订单</span>
              <strong>{tradeSummary?.sellerOrderCount ?? 0}</strong>
            </div>
            <div>
              <span>发布商品数</span>
              <strong>{tradeSummary?.publishedProductCount ?? 0}</strong>
            </div>
          </div>
        </div>
      </section>

      <section className="profile-layout">
        <form className="panel compact-form profile-form" onSubmit={handleProfileSubmit}>
          <div className="section-header">
            <div>
              <p className="eyebrow">资料维护</p>
              <h2>修改个人信息</h2>
            </div>
          </div>

          <label>
            邮箱
            <input
              autoComplete="email"
              name="email"
              onChange={(event) => setProfileForm((current) => ({ ...current, email: event.target.value }))}
              placeholder="例如 student@campus.edu"
              type="email"
              value={profileForm.email}
            />
          </label>

          <label>
            手机号
            <input
              autoComplete="tel"
              name="phone"
              onChange={(event) => setProfileForm((current) => ({ ...current, phone: event.target.value }))}
              placeholder="例如 13800000000"
              value={profileForm.phone}
            />
          </label>

          <FeedbackNotice feedback={profileFeedback} onClose={() => setProfileFeedback({ type: '', text: '' })} />

          <button className="primary-btn" disabled={savingProfile} type="submit">
            {savingProfile ? '保存中...' : '保存资料'}
          </button>
        </form>

        <form className="panel compact-form profile-form" onSubmit={handlePasswordSubmit}>
          <div className="section-header">
            <div>
              <p className="eyebrow">账户安全</p>
              <h2>修改密码</h2>
            </div>
          </div>

          <label>
            旧密码
            <input
              autoComplete="current-password"
              onChange={(event) => setPasswordForm((current) => ({ ...current, oldPassword: event.target.value }))}
              placeholder="请输入当前密码"
              type="password"
              value={passwordForm.oldPassword}
            />
          </label>

          <label>
            新密码
            <input
              autoComplete="new-password"
              onChange={(event) => setPasswordForm((current) => ({ ...current, newPassword: event.target.value }))}
              placeholder="请输入新密码"
              type="password"
              value={passwordForm.newPassword}
            />
          </label>

          <FeedbackNotice feedback={passwordFeedback} onClose={() => setPasswordFeedback({ type: '', text: '' })} />

          <button className="primary-btn" disabled={savingPassword} type="submit">
            {savingPassword ? '提交中...' : '更新密码'}
          </button>
        </form>
      </section>

      <section className="panel">
        <div className="section-header">
          <div>
            <p className="eyebrow">数据库会话</p>
            <h2>登录会话记录</h2>
            <p className="panel-copy">这里展示数据库中的登录会话状态、登录 IP、设备信息和失效原因，便于排查账号使用情况。</p>
          </div>
        </div>

        {sessions.length > 0 ? (
          <div className="session-list">
            {sessions.map((session) => (
              <article className="session-card" key={session.sessionId}>
                <div className="session-head">
                  <span className={`status-pill ${statusClass(session.status)}`}>{sessionStatusLabel(session.status)}</span>
                  {session.currentSession && <span className="chip active">当前会话</span>}
                </div>
                <div className="summary-list single-column">
                  <div>
                    <span>登录时间</span>
                    <strong>{formatDate(session.loginTime)}</strong>
                  </div>
                  <div>
                    <span>过期时间</span>
                    <strong>{formatDate(session.expireTime)}</strong>
                  </div>
                  <div>
                    <span>设备信息</span>
                    <strong>{session.clientInfo || '未知设备'}</strong>
                  </div>
                  <div>
                    <span>登录 IP</span>
                    <strong>{session.ipAddress || '--'}</strong>
                  </div>
                  <div>
                    <span>失效原因</span>
                    <strong>{session.revokeReason || '当前未失效'}</strong>
                  </div>
                </div>
              </article>
            ))}
          </div>
        ) : (
          <div className="empty-note">暂无会话记录</div>
        )}
      </section>
    </section>
  )
}
