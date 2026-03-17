export default function FeedbackNotice({ feedback, onClose, className = '' }) {
  if (!feedback?.text) {
    return null
  }

  return (
    <div className={`notice-row ${className}`.trim()}>
      <div className={`inline-message ${feedback.type || 'info'}`}>{feedback.text}</div>
      {onClose && (
        <button aria-label="关闭提示" className="notice-close" onClick={onClose} type="button">
          x
        </button>
      )}
    </div>
  )
}
