export default function Card({ title, action, children, className = "", flush = false }) {
  return (
    <section className={`fn-card ${className}`}>
      {(title || action) && (
        <div className="fn-card-header">
          {title && <h2>{title}</h2>}
          {action}
        </div>
      )}
      <div className={`fn-card-body${flush ? " flush" : ""}`}>{children}</div>
    </section>
  );
}
