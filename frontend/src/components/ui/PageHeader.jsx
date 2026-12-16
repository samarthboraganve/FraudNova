export default function PageHeader({ title, subtitle, actions }) {
  return (
    <div className="fn-page-header">
      <div>
        <h1>{title}</h1>
        {subtitle && <p>{subtitle}</p>}
      </div>
      {actions && <div className="fn-actions">{actions}</div>}
    </div>
  );
}
