import { useEffect, useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Bell, LogOut, Menu, Search, Settings } from "lucide-react";
import { useAuth } from "../../auth/AuthContext";
import { notificationsApi } from "../../api/services";
import { initials } from "../../utils/format";

export const UNREAD_EVENT = "fn:notifications-changed";

export default function Topbar({ onMenu }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [query, setQuery] = useState("");
  const [unread, setUnread] = useState(0);
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef(null);

  useEffect(() => {
    let alive = true;
    const load = () => notificationsApi.unreadCount().then((r) => alive && setUnread(r.unread)).catch(() => {});
    load();
    const timer = setInterval(load, 30000);
    window.addEventListener(UNREAD_EVENT, load);   // pages that mark notifications read ask for an immediate refresh
    return () => { alive = false; clearInterval(timer); window.removeEventListener(UNREAD_EVENT, load); };
  }, []);

  useEffect(() => {
    const close = (e) => { if (menuRef.current && !menuRef.current.contains(e.target)) setMenuOpen(false); };
    document.addEventListener("mousedown", close);
    return () => document.removeEventListener("mousedown", close);
  }, []);

  const submit = (e) => {
    e.preventDefault();
    const q = query.trim();
    navigate(q ? `/transactions?q=${encodeURIComponent(q)}` : "/transactions");
  };

  return (
    <header className="fn-topbar">
      <button type="button" className="fn-icon-btn fn-menu-btn" onClick={onMenu} aria-label="Open menu"><Menu size={18} /></button>
      <form className="fn-search" onSubmit={submit} role="search">
        <Search size={16} aria-hidden="true" />
        <input className="form-control" placeholder="Search transactions by id or merchant..." value={query}
               onChange={(e) => setQuery(e.target.value)} aria-label="Search transactions" />
      </form>
      <div className="fn-topbar-actions">
        <span className="fn-pill" title="Simulation environment: no real money moves"><i />Simulation live</span>
        <Link to="/notifications" className="fn-icon-btn" aria-label={`Notifications${unread ? `, ${unread} unread` : ""}`}>
          <Bell size={18} />
          {unread > 0 && <span className="fn-dot">{unread > 99 ? "99+" : unread}</span>}
        </Link>
        <div className="fn-usermenu" ref={menuRef}>
          <button type="button" className="fn-usermenu-btn" onClick={() => setMenuOpen((o) => !o)} aria-haspopup="menu" aria-expanded={menuOpen}>
            <span className="fn-avatar">{initials(user?.fullName)}</span>
            <span className="d-none d-md-inline fw-semibold">{user?.fullName}</span>
          </button>
          {menuOpen && (
            <div className="fn-dropdown" role="menu">
              <Link to="/profile" role="menuitem" onClick={() => setMenuOpen(false)}><Settings size={16} /> Profile & settings</Link>
              <button type="button" role="menuitem" onClick={() => logout()}><LogOut size={16} /> Sign out</button>
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
