import { Link } from "react-router-dom";
import { Compass } from "lucide-react";
import EmptyState from "../components/ui/EmptyState";

export default function NotFound() {
  return <EmptyState icon={Compass} title="Page not found" hint="The page you are looking for does not exist or has moved." action={<Link to="/" className="btn btn-primary mt-2">Go to dashboard</Link>} />;
}
