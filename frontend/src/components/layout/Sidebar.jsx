import { Fragment } from "react";
import { NavLink } from "react-router-dom";
import { PanelLeftClose, PanelLeftOpen, ShieldCheck } from "lucide-react";
import { useAuth } from "../../auth/AuthContext";
import { initials } from "../../utils/format";
import { ROLE_LABELS } from "../../utils/risk";
import { visibleNav } from "./navigation";

export default function Sidebar({ collapsed, onToggle, mobileOpen, onNavigate }) {
  const { user } = useAuth();
  const items = visibleNav(user);
  const mainRole = (user?.roles || []).includes("ADMIN") ? "ADMIN" : (user?.roles || []).includes("FRAUD_ANALYST") ? "FRAUD_ANALYST" : "USER";

  return (
    <aside className={`fn-sidebar${collapsed ? " collapsed" : ""}${mobileOpen ? " open" : ""}`} aria-label="Main navigation">
      <div className="fn-brand">
        <span className="fn-brand-mark"><ShieldCheck size={20} color="#fff" aria-hidden="true" /></span>
        <span className="fn-brand-text">FraudNova</span>
      </div>
      <button type="button" className="fn-collapse-btn" onClick={onToggle} aria-label={collapsed ? "Show panel" : "Hide panel"}>
        {collapsed ? <PanelLeftOpen size={18} /> : <PanelLeftClose size={18} />}
        <span className="fn-nav-label">Hide Panel</span>
      </button>
      <nav className="fn-nav">
        {items.map((item, index) => (
          <Fragment key={item.to}>
            {(index === 0 || items[index - 1].group !== item.group) && <div className="fn-nav-group">{item.group}</div>}
            <NavLink to={item.to} onClick={onNavigate} title={collapsed ? item.label : undefined}>
              <item.icon size={19} aria-hidden="true" />
              <span className="fn-nav-label">{item.label}</span>
            </NavLink>
          </Fragment>
        ))}
      </nav>
      <div className="fn-userchip">
        <span className="fn-avatar">{initials(user?.fullName)}</span>
        <div className="fn-userchip-text">
          <div>{user?.fullName}</div>
          <div>{ROLE_LABELS[mainRole]}</div>
        </div>
      </div>
    </aside>
  );
}
