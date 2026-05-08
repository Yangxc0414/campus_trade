import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { request } from '../api/client'
import FeedbackNotice from '../components/FeedbackNotice'
import { useAuth } from '../context/auth-context'

const PHONE_REGEX = /^1[3-9]\d{9}$/

function normalizePhoneInput(value) {
  return value.replace(/\D/g, '').slice(0, 11)
}

export default function AuthPage() {
  const [mode, setMode] = useState('login')
  const [form, setForm] = useState({
    username: '',
    password: '',
    email: '',
    phone: '',
  })
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [loading, setLoading] = useState(false)
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const { isAuthenticated, setAuthData } = useAuth()

  useEffect(() => {
    if (isAuthenticated) {
      navigate(searchParams.get('redirect') || '/', { replace: true })
    }
  }, [isAuthenticated, navigate, searchParams])

  const handleChange = (event) => {
    const { name, value } = event.target
    setForm((current) => ({
      ...current,
      [name]: name === 'phone' ? normalizePhoneInput(value) : value,
    }))
  }

  const switchMode = (nextMode) => {
    setMode(nextMode)
    setFeedback({ type: '', text: '' })
  }

  const isFormReady =
    form.username.trim() &&
    form.password.trim() &&
    (mode === 'login' || (form.email.trim() && PHONE_REGEX.test(form.phone)))

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (!isFormReady) {
      setFeedback({ type: 'danger', text: '请先完整填写表单信息' })
      return
    }

    setLoading(true)
    setFeedback({ type: '', text: '' })

    try {
      if (mode === 'register' && !PHONE_REGEX.test(form.phone)) {
        setFeedback({ type: 'danger', text: '请输入正确的 11 位手机号' })
        return
      }

      const path = mode === 'login' ? '/auth/login' : '/auth/register'
      const payload =
        mode === 'login'
          ? { username: form.username.trim(), password: form.password }
          : {
              username: form.username.trim(),
              password: form.password,
              email: form.email.trim(),
              phone: form.phone.trim(),
            }
      const response = await request(path, {
        method: 'POST',
        body: payload,
      })
      setAuthData(response)
      navigate(searchParams.get('redirect') || '/', { replace: true })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setLoading(false)
    }
  }

  return (
    <section className="auth-page">
      <div className="auth-intro panel">
        <p className="eyebrow">Campus Trade</p>
        <h1>让闲置物品在校园里继续流动</h1>
        <p className="panel-copy">
          平台覆盖商品发布、审核、下单、评价、举报与后台统计。当前版本已将商品图片、登录会话、审核历史、
          订单流转和系统公告全部切换为 Oracle 11g 持久化。
        </p>
        <div className="auth-metrics">
          <div>
            <strong>Oracle 11g</strong>
            <span>核心业务数据统一入库</span>
          </div>
          <div>
            <strong>Spring Boot</strong>
            <span>JWT + 数据库会话校验</span>
          </div>
          <div>
            <strong>React SPA</strong>
            <span>前后端分离交互</span>
          </div>
        </div>
        <div className="auth-tip-row">
          <span className="summary-pill">管理员：admin / 123456</span>
          <span className="summary-pill">普通用户：张同学 / 123456</span>
        </div>
      </div>

      <div className="auth-form panel">
        <div className="mode-switch">
          <button className={mode === 'login' ? 'active' : ''} onClick={() => switchMode('login')} type="button">
            登录
          </button>
          <button className={mode === 'register' ? 'active' : ''} onClick={() => switchMode('register')} type="button">
            注册
          </button>
        </div>

        <form onSubmit={handleSubmit}>
          <label>
            用户名
            <input
              autoComplete={mode === 'login' ? 'username' : 'new-username'}
              name="username"
              onChange={handleChange}
              placeholder="请输入用户名"
              value={form.username}
            />
          </label>

          <label>
            密码
            <input
              autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
              name="password"
              onChange={handleChange}
              placeholder="请输入密码"
              type="password"
              value={form.password}
            />
          </label>

          {mode === 'register' && (
            <>
              <label>
                邮箱
                <input
                  autoComplete="email"
                  name="email"
                  onChange={handleChange}
                  placeholder="例如 student@campus.edu"
                  type="email"
                  value={form.email}
                />
              </label>

              <label>
                手机号
                <input
                  autoComplete="tel"
                  inputMode="tel"
                  maxLength="11"
                  name="phone"
                  onChange={handleChange}
                  pattern="1[3-9]\d{9}"
                  placeholder="例如 13800000000"
                  value={form.phone}
                />
              </label>
            </>
          )}

          <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

          <button className="primary-btn block" disabled={loading || !isFormReady} type="submit">
            {loading ? '提交中...' : mode === 'login' ? '立即登录' : '创建账号'}
          </button>
        </form>

        <small className="auth-footnote">注册后默认进入普通用户角色，管理员授权、公告维护和统计分析统一在后台处理。</small>
      </div>
    </section>
  )
}
