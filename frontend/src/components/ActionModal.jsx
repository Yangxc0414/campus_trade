export default function ActionModal({
  open,
  title,
  description,
  noteLabel,
  notePlaceholder,
  noteValue,
  confirmLabel = '确认',
  cancelLabel = '取消',
  tone = 'primary',
  loading = false,
  onNoteChange,
  onConfirm,
  onClose,
}) {
  if (!open) {
    return null
  }

  return (
    <div className="modal-backdrop" role="presentation">
      <div aria-modal="true" className="modal-card" role="dialog">
        <div className="modal-header">
          <div>
            <p className="eyebrow">操作确认</p>
            <h3>{title}</h3>
          </div>
          <button aria-label="关闭弹窗" className="notice-close" disabled={loading} onClick={onClose} type="button">
            x
          </button>
        </div>

        {description && <p className="modal-description">{description}</p>}

        {typeof onNoteChange === 'function' && (
          <label>
            {noteLabel || '说明'}
            <textarea
              name="modalNote"
              onChange={(event) => onNoteChange(event.target.value)}
              placeholder={notePlaceholder}
              rows="4"
              value={noteValue}
            />
          </label>
        )}

        <div className="modal-actions">
          <button className="ghost-btn" disabled={loading} onClick={onClose} type="button">
            {cancelLabel}
          </button>
          <button
            className={tone === 'danger' ? 'danger-btn' : 'primary-btn'}
            disabled={loading}
            onClick={onConfirm}
            type="button"
          >
            {loading ? (
              <>
                <span aria-hidden="true" className="button-spinner" />
                处理中...
              </>
            ) : (
              confirmLabel
            )}
          </button>
        </div>
      </div>
    </div>
  )
}
