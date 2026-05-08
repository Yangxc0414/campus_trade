import { useEffect, useEffectEvent, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { request } from '../api/client'
import FeedbackNotice from '../components/FeedbackNotice'
import ReputationPanel from '../components/ReputationPanel'
import { useAuth } from '../context/auth-context'
import { formatDate, formatPrice, formatRatingCount, formatRatingValue, sessionStatusLabel, statusClass } from '../lib/format'

const PHONE_REGEX = /^1[3-9]\d{9}$/
const SESSION_PAGE_SIZE = 5

function normalizePhoneInput(value) {
  return value.replace(/\D/g, '').slice(0, 11)
}

const profilePrimaryTabs = [
  ['settings', '设置'],
  ['trade', '交易数据'],
]

const profileSettingsTabs = [
  ['account', '账号资料'],
  ['security', '安全'],
]

const adminShortcuts = [
  {
    to: '/orders',
    title: '订单中心',
    description: '回到管理员订单工作台继续核对交易流转。',
  },
  {
    to: '/support',
    title: '客服会话',
    description: '处理用户反馈、AI 客服回复和人工跟进。',
  },
  {
    to: '/admin',
    title: '管理后台',
    description: '继续审核、举报、统计和系统维护任务。',
  },
]

const userShortcuts = [
  {
    to: '/orders',
    title: '订单中心',
    description: '查看买入、卖出订单与状态变化。',
  },
  {
    to: '/publish',
    title: '发布商品',
    description: '继续发布出售或求购信息。',
  },
  {
    to: '/support',
    title: '联系客服',
    description: '遇到订单、审核或账号问题时直接沟通。',
  },
]

function MetricCard({ label, value, hint }) {
  return (
    <div className="stat-card ops-metric-card">
      <span>{label}</span>
      <strong>{value}</strong>
      <small>{hint}</small>
    </div>
  )
}

export default function ProfilePage() {
  const navigate = useNavigate()
  const { user, updateUser, logout, refreshProfile, isAdmin } = useAuth()
  const [activePrimaryTab, setActivePrimaryTab] = useState('settings')
  const [activeSettingsTab, setActiveSettingsTab] = useState('account')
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
  const [sessionPage, setSessionPage] = useState(1)
  const sessionPageCount = Math.max(Math.ceil(sessions.length / SESSION_PAGE_SIZE), 1)
  const pagedSessions = sessions.slice((sessionPage - 1) * SESSION_PAGE_SIZE, sessionPage * SESSION_PAGE_SIZE)
  const hiddenSessionCount = Math.max(sessions.length - pagedSessions.length, 0)
  const currentSessionCount = sessions.filter((session) => session.currentSession).length
  const activeSessionCount = sessions.filter((session) => session.status === 'ACTIVE').length
  const contactCompleteCount = [user?.email, user?.phone].filter(Boolean).length
  const completionLabel = `${contactCompleteCount}/2`
  const profileShortcuts = isAdmin ? adminShortcuts : userShortcuts
  const accountFeedback = profileFeedback.type ? profileFeedback : passwordFeedback
  const metrics = [
    ['会话记录', sessions.length, '用于回看最近登录和安全状态'],
    ['有效会话', activeSessionCount, '仍在生效的登录会话'],
    ['资料完成度', completionLabel, '邮箱和手机号越完整，联系越方便'],
    ['卖家评分', formatRatingValue(user?.rating), formatRatingCount(user?.ratingCount)],
  ]

  useEffect(() => {
    setProfileForm({
      email: user?.email ?? '',
      phone: user?.phone ?? '',
    })
  }, [user])

  useEffect(() => {
    setSessionPage((current) => Math.min(current, sessionPageCount))
  }, [sessionPageCount])

  const loadProfileData = useEffectEvent(async (activeRef) => {
    try {
      const [, summary, sessionData] = await Promise.all([
        refreshProfile(),
        request('/users/me/trade-summary'),
        request('/users/me/sessions'),
      ])
      if (activeRef.current) {
        setTradeSummary(summary)
        setSessions(sessionData)
      }
    } catch {
      if (activeRef.current) {
        setTradeSummary(null)
        setSessions([])
      }
    }
  })

  useEffect(() => {
    const activeRef = { current: true }

    loadProfileData(activeRef)

    return () => {
      activeRef.current = false
    }
  }, [])

  const handleProfileSubmit = async (event) => {
    event.preventDefault()
    const normalizedPhone = normalizePhoneInput(profileForm.phone)
    if (!PHONE_REGEX.test(normalizedPhone)) {
      setProfileFeedback({ type: 'danger', text: '请输入正确的 11 位手机号' })
      return
    }

    setSavingProfile(true)
    setProfileFeedback({ type: '', text: '' })

    try {
      const response = await request('/users/me', {
        method: 'PUT',
        body: {
          ...profileForm,
          phone: normalizedPhone,
        },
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
    <section className="page-stack profile-page">
      <section className="panel ops-page-hero profile-hero">
        <div className="ops-page-copy">
          <div>
            <p className="eyebrow">账户信息</p>
            <h1>{user?.username}</h1>
            <p className="panel-copy">
              {isAdmin
                ? '管理员把账号资料、安全设置和工作台入口放在同一屏里，会更容易在处理订单、客服和后台任务时切换上下文。'
                : '把账号资料、安全设置和交易数据拆开管理，个人中心会更清晰，也更符合日常使用习惯。'}
            </p>
          </div>

          <div className="summary-strip">
            <span>角色：{user?.role === 'ADMIN' ? '管理员' : '普通用户'}</span>
            <span>注册时间：{formatDate(user?.registerTime)}</span>
            <span>联系电话：{user?.phone || '未填写'}</span>
            <span>最近登录：{sessions[0]?.loginTime ? formatDate(sessions[0].loginTime) : '暂无记录'}</span>
          </div>

          <div className="ops-shortcut-grid">
            {profileShortcuts.map((item) => (
              <Link className="ops-shortcut-card" key={item.to} to={item.to}>
                <strong>{item.title}</strong>
                <p>{item.description}</p>
              </Link>
            ))}
          </div>
        </div>

        <div className="ops-metric-grid">
          {metrics.map(([label, value, hint]) => (
            <MetricCard hint={hint} key={label} label={label} value={value} />
          ))}
        </div>
      </section>

      <FeedbackNotice
        feedback={accountFeedback}
        onClose={() => {
          setProfileFeedback({ type: '', text: '' })
          setPasswordFeedback({ type: '', text: '' })
        }}
      />

      <section className="panel profile-overview-card">
        <div className="section-header section-header-wrap">
          <div>
            <p className="eyebrow">账户总览</p>
            <h2>{isAdmin ? '管理员账号概览' : '个人账号概览'}</h2>
            <p className="panel-copy">把身份、信誉、会话和联系方式拆成小卡片，关键信息一眼就能扫到。</p>
          </div>
          <div className="summary-strip">
            <span>当前会话 {currentSessionCount}</span>
            <span>有效会话 {activeSessionCount}</span>
            <span>资料完成度 {completionLabel}</span>
          </div>
        </div>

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
            <strong>{formatRatingValue(user?.rating)}</strong>
            <small>{formatRatingCount(user?.ratingCount)}</small>
          </div>
          <div>
            <span>联系电话</span>
            <strong>{user?.phone || '未填写'}</strong>
          </div>
        </div>
      </section>

      <section className="panel profile-tab-shell">
        <div className="status-tabs profile-tabs profile-primary-tabs">
          {profilePrimaryTabs.map(([key, label]) => (
            <button
              className={activePrimaryTab === key ? 'status-tab active' : 'status-tab'}
              key={key}
              onClick={() => setActivePrimaryTab(key)}
              type="button"
            >
              {label}
            </button>
          ))}
        </div>

        {activePrimaryTab === 'settings' && (
          <div className="status-tabs profile-tabs profile-secondary-tabs">
            {profileSettingsTabs.map(([key, label]) => (
              <button
                className={activeSettingsTab === key ? 'status-tab active' : 'status-tab'}
                key={key}
                onClick={() => setActiveSettingsTab(key)}
                type="button"
              >
                {label}
              </button>
            ))}
          </div>
        )}

        {activePrimaryTab === 'settings' && activeSettingsTab === 'account' && (
          <div className="profile-tab-grid">
            <div className="panel inset profile-summary profile-info-card">
              <p className="eyebrow">资料概览</p>
              <h2>当前账户资料</h2>
              <div className="summary-list">
                <div>
                  <span>邮箱</span>
                  <strong>{user?.email || '未填写'}</strong>
                </div>
                <div>
                  <span>手机号</span>
                  <strong>{user?.phone || '未填写'}</strong>
                </div>
                <div>
                  <span>当前身份</span>
                  <strong>{user?.role === 'ADMIN' ? '后台管理账号' : '普通交易账号'}</strong>
                </div>
                <div>
                  <span>最近登录</span>
                  <strong>{sessions[0]?.loginTime ? formatDate(sessions[0].loginTime) : '暂无记录'}</strong>
                </div>
              </div>
              <div className="summary-strip profile-callout-strip">
                <span>{user?.email ? '邮箱已绑定' : '邮箱待补充'}</span>
                <span>{user?.phone ? '手机号已绑定' : '手机号待补充'}</span>
                <span>{isAdmin ? '当前可进入管理后台' : '当前为普通交易身份'}</span>
              </div>
            </div>

            <form className="panel inset compact-form profile-form profile-form-card" onSubmit={handleProfileSubmit}>
              <div className="section-header">
                <div>
                  <p className="eyebrow">资料维护</p>
                  <h2>修改个人信息</h2>
                  <p className="panel-copy">常用联系方式建议保持最新，后续订单和客服沟通会更方便。</p>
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
                  inputMode="tel"
                  maxLength="11"
                  name="phone"
                  onChange={(event) => setProfileForm((current) => ({ ...current, phone: normalizePhoneInput(event.target.value) }))}
                  pattern="1[3-9]\d{9}"
                  placeholder="例如 13800000000"
                  value={profileForm.phone}
                />
              </label>

              <FeedbackNotice feedback={profileFeedback} onClose={() => setProfileFeedback({ type: '', text: '' })} />

              <button className="primary-btn" disabled={savingProfile} type="submit">
                {savingProfile ? (
                  <>
                    <span aria-hidden="true" className="button-spinner" />
                    保存中...
                  </>
                ) : (
                  '保存资料'
                )}
              </button>
            </form>
          </div>
        )}

        {activePrimaryTab === 'settings' && activeSettingsTab === 'security' && (
          <div className="profile-tab-grid">
            <form className="panel inset compact-form profile-form profile-form-card" onSubmit={handlePasswordSubmit}>
              <div className="section-header">
                <div>
                  <p className="eyebrow">账户安全</p>
                  <h2>修改密码</h2>
                  <p className="panel-copy">修改完成后会自动退出当前登录，重新进入能确保会话和凭证一起刷新。</p>
                </div>
              </div>

              <label>
                旧密码
                <input
                  autoComplete="current-password"
                  name="oldPassword"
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
                  name="newPassword"
                  onChange={(event) => setPasswordForm((current) => ({ ...current, newPassword: event.target.value }))}
                  placeholder="请输入新密码"
                  type="password"
                  value={passwordForm.newPassword}
                />
              </label>

              <FeedbackNotice feedback={passwordFeedback} onClose={() => setPasswordFeedback({ type: '', text: '' })} />

              <button className="primary-btn" disabled={savingPassword} type="submit">
                {savingPassword ? (
                  <>
                    <span aria-hidden="true" className="button-spinner" />
                    提交中...
                  </>
                ) : (
                  '更新密码'
                )}
              </button>
            </form>

            <div className="panel inset profile-security-card">
              <div className="section-header">
                <div>
                  <p className="eyebrow">最近会话</p>
                  <h2>登录记录分页查看</h2>
                  <p className="panel-copy">每页展示 5 条登录记录，把当前会话、设备信息和失效原因放在一屏里，更容易发现异常登录。</p>
                </div>
              </div>

              <div className="summary-strip profile-callout-strip">
                <span>当前会话 {currentSessionCount}</span>
                <span>有效会话 {activeSessionCount}</span>
                <span>第 {sessionPage} / {sessionPageCount} 页</span>
              </div>

              {pagedSessions.length > 0 ? (
                <>
                  <div className="session-compact-list">
                    {pagedSessions.map((session) => (
                      <article className="session-row" key={session.sessionId}>
                        <div className="session-row-top">
                          <div className="session-row-title">
                            <strong>{formatDate(session.loginTime)}</strong>
                            {session.currentSession && <span className="chip active">当前会话</span>}
                          </div>
                          <span className={`status-pill ${statusClass(session.status)}`}>{sessionStatusLabel(session.status)}</span>
                        </div>

                        <div className="session-row-meta">
                          <span>IP：{session.ipAddress || '--'}</span>
                          <span>{session.logoutTime ? `退出：${formatDate(session.logoutTime)}` : `过期：${formatDate(session.expireTime)}`}</span>
                        </div>

                        <p className="session-row-device" title={session.clientInfo || '未知设备'}>
                          {session.clientInfo || '未知设备'}
                        </p>

                        {session.revokeReason && session.status !== 'ACTIVE' && (
                          <small className="session-row-note">失效原因：{session.revokeReason}</small>
                        )}
                      </article>
                    ))}
                  </div>

                  {sessions.length > SESSION_PAGE_SIZE && (
                    <div className="action-row">
                      <button className="ghost-btn" disabled={sessionPage === 1} onClick={() => setSessionPage((current) => Math.max(current - 1, 1))} type="button">
                        上一页
                      </button>
                      <span className="summary-pill">共 {sessions.length} 条记录</span>
                      <button
                        className="ghost-btn"
                        disabled={sessionPage === sessionPageCount}
                        onClick={() => setSessionPage((current) => Math.min(current + 1, sessionPageCount))}
                        type="button"
                      >
                        下一页
                      </button>
                    </div>
                  )}

                  {hiddenSessionCount > 0 && <p className="helper-text">当前页之外还有 {sessions.length - pagedSessions.length} 条登录记录，可翻页继续查看。</p>}
                </>
              ) : (
                <div className="empty-note">暂无会话记录</div>
              )}
            </div>
          </div>
        )}

        {activePrimaryTab === 'trade' && (
          <div className="profile-tab-grid">
            <div className="panel inset profile-summary profile-trade-card">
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

            <ReputationPanel
              description="这张画像会展示给潜在买家，综合描述一致、沟通效率、履约稳定性和风险记录形成。"
              eyebrow="交易与信誉"
              perspective="owner"
              rating={user?.rating}
              ratingCount={user?.ratingCount}
              reputation={user?.reputation}
              title="信誉画像"
            />
          </div>
        )}
      </section>
    </section>
  )
}
