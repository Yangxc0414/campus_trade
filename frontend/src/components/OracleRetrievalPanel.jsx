import { useEffect, useRef } from 'react'
import { confidenceLabel, formatDate, modelDisplayName } from '../lib/format'

const presetQuestions = [
  '当前 Oracle 里有哪些关键表、视图、序列和触发器值得答辩展示？',
  '最近哪些商品卖得最火，哪些库存积压最明显？',
  '哪些卖家需要重点关注，依据是什么？',
  '最近举报、订单和公告里有哪些需要管理员优先处理的信号？',
]

const oracleScopeShortcuts = [
  {
    scope: 'DATABASE',
    label: '数据库结构',
    question: '当前 Oracle 里有哪些关键表、视图、序列和触发器值得答辩展示？',
  },
  {
    scope: 'MARKET',
    label: '商品处理',
    question: '最近哪些商品卖得最火，哪些库存积压最明显？',
  },
  {
    scope: 'SELLER',
    label: '卖家画像',
    question: '哪些卖家需要重点关注，依据是什么？',
  },
  {
    scope: 'ORDER',
    label: '订单中心',
    question: '最近订单里有哪些需要管理员优先处理的信号？',
  },
  {
    scope: 'RISK',
    label: '举报处理',
    question: '最近举报、订单和公告里有哪些需要管理员优先处理的信号？',
  },
]

function ListBlock({ title, items, emptyText }) {
  return (
    <section className="ops-ai-section">
      <div className="ops-ai-section-head">
        <strong>{title}</strong>
        <span className="summary-pill">{items?.length || 0}</span>
      </div>
      {items?.length ? (
        <ul className="ops-ai-list">
          {items.map((item) => <li key={`${title}-${item}`}>{item}</li>)}
        </ul>
      ) : (
        <p className="helper-text">{emptyText}</p>
      )}
    </section>
  )
}

export default function OracleRetrievalPanel({
  insight,
  loading,
  notice,
  question,
  onCloseNotice,
  onQuestionChange,
  onGenerate,
  onGenerateShortcut,
}) {
  const outputRef = useRef(null)

  useEffect(() => {
    if (!insight || loading) {
      return
    }
    outputRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }, [insight, loading])

  return (
    <div className="panel inset ops-ai-panel oracle-agent-panel">
      <div className="ops-ai-hero">
        <div className="ops-ai-copy">
          <p className="eyebrow">Oracle 检索型 Agent</p>
          <h3>受控工具读取 Oracle，再由 AI 做总结</h3>
          <p className="maintenance-card-copy">
            这个助手不会直接拿数据库权限给模型，而是先由后端按规则读取 Oracle 里的视图、物化视图、业务表和数据字典，
            再把本次实际使用的工具轨迹与数据来源一起展示出来。
          </p>
        </div>
        <div className="maintenance-chip-row">
          <span className="summary-pill">只读快照</span>
          <span className="summary-pill">受控工具</span>
          <span className="summary-pill">人工确认执行</span>
          {insight?.model ? <span className="summary-pill">{modelDisplayName(insight.model)}</span> : null}
        </div>
      </div>

      <div className="oracle-ai-preset-row">
        {presetQuestions.map((item) => (
          <button className="ghost-btn" disabled={loading} key={item} onClick={() => onQuestionChange(item)} type="button">
            {item}
          </button>
        ))}
      </div>

      <label className="ops-ai-prompt">
        想让 Oracle 检索助手回答什么？
        <textarea
          name="oracleInsightQuestion"
          onChange={(event) => onQuestionChange(event.target.value)}
          placeholder="例如：当前 Oracle 里有哪些关键对象可用于答辩展示？最近哪些商品热销、哪些订单和举报需要优先人工处理？"
          rows="4"
          value={question}
        />
      </label>

      <div className="ops-ai-toolbar">
        <button className="primary-btn" disabled={loading} onClick={onGenerate} type="button">
          {loading ? '检索分析生成中...' : '生成 Oracle 检索总结'}
        </button>
        <p className="helper-text">
          适合展示“agent 不直接碰数据库，而是通过受控工具读取 Oracle 真相源”的实现方式。
        </p>
      </div>

      {notice?.text ? (
        <div className={`inline-message oracle-ai-notice ${notice.type || 'info'}`}>
          <span>{notice.text}</span>
          {onCloseNotice ? (
            <button aria-label="关闭提示" className="notice-close" onClick={onCloseNotice} type="button">
              x
            </button>
          ) : null}
        </div>
      ) : null}

      {loading ? (
        <div className="loading-state oracle-ai-loading">正在读取 Oracle 受控工具快照并生成总结...</div>
      ) : null}

      <div className="oracle-ai-shortcuts">
        {oracleScopeShortcuts.map((shortcut) => (
          <button
            className="ghost-btn"
            disabled={loading}
            key={shortcut.scope}
            onClick={() => onGenerateShortcut?.(shortcut)}
            type="button"
          >
            {shortcut.label}
          </button>
        ))}
      </div>

      {insight ? (
        <div className="ops-ai-output" ref={outputRef}>
          <div className="ops-ai-summary-card">
            <div className="ops-ai-summary-main">
              <p className="eyebrow">本次问题</p>
              <h4>{insight.question}</h4>
              <p>{insight.summary}</p>
              <p>{insight.answer}</p>
            </div>
            <div className="ops-ai-meta">
              <span className="summary-pill">{confidenceLabel(insight.confidence)}</span>
              <span className="summary-pill">{formatDate(insight.generatedAt)}</span>
              <span className="summary-pill">{insight.needsHumanReview ? '仍需人工确认' : '仅供参考'}</span>
            </div>
          </div>

          <div className="ops-ai-grid">
            <ListBlock title="关键发现" items={insight.keyFindings} emptyText="本次没有返回额外关键发现。" />
            <ListBlock title="人工建议" items={insight.actionSuggestions} emptyText="本次没有返回额外人工建议。" />
          </div>

          <div className="ops-ai-grid">
            <section className="ops-ai-section">
              <div className="ops-ai-section-head">
                <strong>受控工具轨迹</strong>
                <span className="summary-pill">{insight.toolCalls?.length || 0}</span>
              </div>
              {insight.toolCalls?.length ? (
                <div className="oracle-tool-list">
                  {insight.toolCalls.map((tool) => (
                    <article className="oracle-tool-card" key={tool.toolName}>
                      <div className="oracle-tool-head">
                        <strong>{tool.displayName}</strong>
                        <span className="summary-pill">{tool.rowCount} 项</span>
                      </div>
                      <p>{tool.purpose}</p>
                      {tool.oracleObjects?.length ? (
                        <div className="oracle-tool-meta">
                          {tool.oracleObjects.map((item) => (
                            <code className="oracle-code-pill" key={`${tool.toolName}-${item}`}>{item}</code>
                          ))}
                        </div>
                      ) : null}
                    </article>
                  ))}
                </div>
              ) : (
                <p className="helper-text">本次没有记录到工具调用轨迹。</p>
              )}
            </section>

            <section className="ops-ai-section">
              <div className="ops-ai-section-head">
                <strong>Oracle 数据来源</strong>
                <span className="summary-pill">{insight.oracleSources?.length || 0}</span>
              </div>
              {insight.oracleSources?.length ? (
                <div className="oracle-source-grid">
                  {insight.oracleSources.map((source) => (
                    <article className="oracle-source-card" key={`${source.objectType}-${source.objectName}`}>
                      <div className="oracle-source-head">
                        <strong>{source.objectName}</strong>
                        <span className="summary-pill">{source.objectType}</span>
                      </div>
                      <p>{source.usage}</p>
                    </article>
                  ))}
                </div>
              ) : (
                <p className="helper-text">本次没有返回 Oracle 来源。</p>
              )}
            </section>
          </div>

          <div className="ops-ai-grid">
            <ListBlock title="风险提醒" items={insight.riskFlags} emptyText="本次没有额外风险提醒。" />
            <section className="ops-ai-section">
              <div className="ops-ai-section-head">
                <strong>说明</strong>
              </div>
              <p className="helper-text oracle-ai-scope">{insight.dataScope}</p>
            </section>
          </div>
        </div>
      ) : (
        <div className="empty-note oracle-ai-empty">
          输入一个和 Oracle 结构或业务数据有关的问题后，页面会展示 AI 总结、受控工具轨迹和 Oracle 来源对象。
        </div>
      )}
    </div>
  )
}
