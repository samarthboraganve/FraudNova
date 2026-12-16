import { Inbox } from "lucide-react";

export default function EmptyState({ icon: Icon = Inbox, title = "Nothing to show", hint, action }) {
  return (
    <div className="fn-state">
      <span className="fn-chip neutral"><Icon size={24} /></span>
      <h3>{title}</h3>
      {hint && <p>{hint}</p>}
      {action}
    </div>
  );
}
