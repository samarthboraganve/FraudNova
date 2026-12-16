import { Suspense, useEffect, useState } from "react";
import { Outlet, useLocation } from "react-router-dom";
import Sidebar from "./Sidebar";
import Topbar from "./Topbar";
import { Loading } from "../ui/States";
import { applyDensity } from "../../utils/preferences";

export default function AppLayout() {
  const [collapsed, setCollapsed] = useState(() => localStorage.getItem("fn.sidebar") === "collapsed");
  const [mobileOpen, setMobileOpen] = useState(false);
  const location = useLocation();

  useEffect(() => { applyDensity(); }, []);
  useEffect(() => { setMobileOpen(false); window.scrollTo?.(0, 0); }, [location.pathname]);

  const toggle = () => {
    setCollapsed((c) => {
      localStorage.setItem("fn.sidebar", c ? "expanded" : "collapsed");
      return !c;
    });
  };

  return (
    <div className="fn-shell">
      <Sidebar collapsed={collapsed} onToggle={toggle} mobileOpen={mobileOpen} onNavigate={() => setMobileOpen(false)} />
      <div className="fn-main">
        <Topbar onMenu={() => setMobileOpen((o) => !o)} />
        <main className="fn-content"><Suspense fallback={<Loading />}><Outlet /></Suspense></main>
      </div>
    </div>
  );
}
