import { useState } from "react";
import { act, fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { renderHook, waitFor } from "@testing-library/react";
import { Activity } from "lucide-react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { Badge, RiskBadge, RiskBar, SeverityIcon, StatusBadge } from "../components/ui/Badges";
import StatCard from "../components/ui/StatCard";
import DataTable from "../components/ui/DataTable";
import Pagination from "../components/ui/Pagination";
import Modal, { ConfirmDialog } from "../components/ui/Modal";
import { ToastProvider, useToast } from "../components/ui/Toast";
import Field from "../components/ui/Field";
import Segmented from "../components/ui/Segmented";
import { ErrorState } from "../components/ui/States";
import BarList from "../components/charts/BarList";
import ShapFactors from "../components/domain/ShapFactors";
import RuleMatches from "../components/domain/RuleMatches";
import AssessmentSummary from "../components/domain/AssessmentSummary";
import { useAsync, useDebounce } from "../hooks/useAsync";
import { assessment, explanation } from "./fixtures";

afterEach(() => vi.useRealTimers());

describe("badges", () => {
  it("renders readable text with the right tone", () => {
    const { container } = render(<><RiskBadge category="CRITICAL" /><StatusBadge status="UNDER_ANALYSIS" /><Badge tone="info">x</Badge></>);
    expect(screen.getByText("Critical")).toHaveClass("danger");
    expect(screen.getByText("Under analysis")).toHaveClass("info");
    expect(container.querySelectorAll(".fn-badge")).toHaveLength(3);
  });
  it("shows a dash for missing values", () => {
    render(<RiskBadge category={undefined} />);
    expect(screen.getByText("-")).toBeInTheDocument();
  });
  it("RiskBar clamps and colours the score", () => {
    const { container, rerender } = render(<RiskBar score={150} />);
    expect(container.querySelector(".fn-riskbar-fill")).toHaveStyle({ width: "100%" });
    expect(container.querySelector(".fn-riskbar-fill")).toHaveClass("danger");
    rerender(<RiskBar score={12} />);
    expect(container.querySelector(".fn-riskbar-fill")).toHaveClass("success");
    rerender(<RiskBar score={undefined} />);
    expect(screen.getByText("-")).toBeInTheDocument();
  });
  it("SeverityIcon has an accessible label", () => {
    render(<SeverityIcon severity="CRITICAL" />);
    expect(screen.getByLabelText("Critical")).toBeInTheDocument();
  });
});

describe("StatCard", () => {
  it("shows label, value and hint, or a skeleton while loading", () => {
    const { rerender } = render(<StatCard label="Approved" value="100" icon={Activity} hint="of 120" />);
    expect(screen.getByText("Approved")).toBeInTheDocument();
    expect(screen.getByText("100")).toBeInTheDocument();
    expect(screen.getByText("of 120")).toBeInTheDocument();
    rerender(<StatCard label="Approved" value="100" loading />);
    expect(screen.queryByText("100")).not.toBeInTheDocument();
  });
});

describe("DataTable", () => {
  const columns = [{ key: "name", header: "Name" }, { key: "n", header: "Count", align: "right", render: (r) => `#${r.n}` }];
  it("renders rows and handles clicks and Enter", async () => {
    const onRowClick = vi.fn();
    render(<DataTable columns={columns} rows={[{ id: 1, name: "alpha", n: 1 }, { id: 2, name: "beta", n: 2 }]} onRowClick={onRowClick} />);
    expect(screen.getByText("alpha")).toBeInTheDocument();
    expect(screen.getByText("#2")).toBeInTheDocument();
    await userEvent.click(screen.getByText("beta"));
    expect(onRowClick).toHaveBeenCalledWith({ id: 2, name: "beta", n: 2 });
    fireEvent.keyDown(screen.getByText("alpha").closest("tr"), { key: "Enter" });
    expect(onRowClick).toHaveBeenCalledTimes(2);
  });
  it("shows skeleton rows while loading and hides stale rows", () => {
    render(<DataTable columns={columns} rows={[{ id: 1, name: "alpha", n: 1 }]} loading />);
    expect(screen.getAllByTestId("skeleton-row")).toHaveLength(5);
    expect(screen.queryByText("alpha")).not.toBeInTheDocument();
  });
  it("shows an empty state", () => {
    render(<DataTable columns={columns} rows={[]} emptyTitle="No data" emptyHint="Nothing here" />);
    expect(screen.getByText("No data")).toBeInTheDocument();
    expect(screen.getByText("Nothing here")).toBeInTheDocument();
  });
});

describe("Pagination", () => {
  it("shows the range and moves between pages", async () => {
    const onChange = vi.fn();
    render(<Pagination page={1} size={15} totalElements={40} totalPages={3} onChange={onChange} />);
    expect(screen.getByText("Showing 16-30 of 40")).toBeInTheDocument();
    await userEvent.click(screen.getByLabelText("Next page"));
    expect(onChange).toHaveBeenLastCalledWith(2);
    await userEvent.click(screen.getByLabelText("Previous page"));
    expect(onChange).toHaveBeenLastCalledWith(0);
  });
  it("disables the edges and renders nothing when empty", () => {
    const { container, rerender } = render(<Pagination page={0} size={15} totalElements={5} totalPages={1} onChange={() => {}} />);
    expect(screen.getByLabelText("Previous page")).toBeDisabled();
    expect(screen.getByLabelText("Next page")).toBeDisabled();
    rerender(<Pagination page={0} size={15} totalElements={0} totalPages={0} onChange={() => {}} />);
    expect(container).toBeEmptyDOMElement();
  });
});

describe("Modal and ConfirmDialog", () => {
  it("is not rendered when closed and closes on Escape or backdrop", async () => {
    const onClose = vi.fn();
    const { rerender, container } = render(<Modal open={false} title="T" onClose={onClose}>body</Modal>);
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    rerender(<Modal open title="T" onClose={onClose}>body</Modal>);
    expect(screen.getByRole("dialog", { name: "T" })).toBeInTheDocument();
    fireEvent.keyDown(document, { key: "Escape" });
    expect(onClose).toHaveBeenCalledTimes(1);
    fireEvent.mouseDown(container.ownerDocument.querySelector(".fn-overlay"));
    expect(onClose).toHaveBeenCalledTimes(2);
  });
  it("keeps focus in a field while the parent re-renders with a new inline onClose on every keystroke", async () => {
    function Parent() {
      const [text, setText] = useState("");
      return (
        <Modal open title="Note" onClose={() => setText("")}>
          <input aria-label="note" value={text} onChange={(e) => setText(e.target.value)} />
        </Modal>
      );
    }
    render(<Parent />);
    await userEvent.type(screen.getByLabelText("note"), "hello world");
    expect(screen.getByLabelText("note")).toHaveValue("hello world");
  });
  it("Escape does nothing while the modal is locked (onClose undefined)", () => {
    render(<Modal open title="Locked" onClose={undefined}>x</Modal>);
    fireEvent.keyDown(document, { key: "Escape" });
    expect(screen.getByRole("dialog")).toBeInTheDocument();
  });
  it("ConfirmDialog confirms, cancels and locks while busy", async () => {
    const onConfirm = vi.fn(); const onCancel = vi.fn();
    const { rerender } = render(<ConfirmDialog open title="Delete?" message="Sure?" confirmLabel="Yes" onConfirm={onConfirm} onCancel={onCancel} />);
    await userEvent.click(screen.getByRole("button", { name: "Yes" }));
    await userEvent.click(screen.getByRole("button", { name: "Cancel" }));
    expect(onConfirm).toHaveBeenCalledTimes(1);
    expect(onCancel).toHaveBeenCalledTimes(1);
    rerender(<ConfirmDialog open title="Delete?" message="Sure?" busy onConfirm={onConfirm} onCancel={onCancel} />);
    expect(screen.getByRole("button", { name: "Working..." })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Cancel" })).toBeDisabled();
  });
});

describe("Toast", () => {
  function Trigger() {
    const toast = useToast();
    return <><button onClick={() => toast.success("Saved!")}>ok</button><button onClick={() => toast.error("Broke")}>bad</button></>;
  }
  it("shows messages and dismisses them manually", async () => {
    render(<ToastProvider><Trigger /></ToastProvider>);
    await userEvent.click(screen.getByText("ok"));
    expect(screen.getByText("Saved!")).toBeInTheDocument();
    await userEvent.click(screen.getByLabelText("Dismiss"));
    expect(screen.queryByText("Saved!")).not.toBeInTheDocument();
  });
  it("dismisses automatically", () => {
    vi.useFakeTimers();
    render(<ToastProvider duration={1000}><Trigger /></ToastProvider>);
    fireEvent.click(screen.getByText("bad"));
    expect(screen.getByText("Broke")).toBeInTheDocument();
    act(() => { vi.advanceTimersByTime(1100); });
    expect(screen.queryByText("Broke")).not.toBeInTheDocument();
  });
  it("must be used inside the provider", () => {
    const spy = vi.spyOn(console, "error").mockImplementation(() => {});
    expect(() => render(<Trigger />)).toThrow(/ToastProvider/);
    spy.mockRestore();
  });
});

describe("forms", () => {
  it("Field links the error to the control for screen readers", () => {
    render(<Field label="Email" error="Required">{(p) => <input {...p} />}</Field>);
    const input = screen.getByLabelText("Email");
    expect(screen.getByRole("alert")).toHaveTextContent("Required");
    expect(input.getAttribute("aria-describedby")).toBe(screen.getByRole("alert").id);
  });
  it("Segmented reports the chosen option", async () => {
    const onChange = vi.fn();
    render(<Segmented label="View" value="a" onChange={onChange} options={[{ value: "a", label: "A" }, { value: "b", label: "B" }]} />);
    expect(screen.getByRole("button", { name: "A" })).toHaveAttribute("aria-pressed", "true");
    await userEvent.click(screen.getByRole("button", { name: "B" }));
    expect(onChange).toHaveBeenCalledWith("b");
  });
  it("ErrorState distinguishes an offline service and offers a retry", async () => {
    const retry = vi.fn();
    render(<ErrorState error={{ status: 503, message: "ML service is unavailable" }} onRetry={retry} />);
    expect(screen.getByText("Not available right now")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: /try again/i }));
    expect(retry).toHaveBeenCalled();
  });
});

describe("domain components", () => {
  it("BarList renders accessible progress bars with a minimum visible width", () => {
    render(<BarList items={[{ label: "HIGH_AMOUNT", value: "11", percent: 100 }, { label: "RAPID", value: "0", percent: 0 }]} />);
    expect(screen.getByRole("progressbar", { name: "HIGH_AMOUNT" })).toHaveAttribute("aria-valuenow", "100");
    expect(screen.getByRole("progressbar", { name: "RAPID" }).firstChild).toHaveStyle({ width: "2%" });
    render(<BarList items={[]} emptyText="none yet" />);
    expect(screen.getByText("none yet")).toBeInTheDocument();
  });
  it("ShapFactors shows direction, sign and drops zero-impact rows", () => {
    render(<ShapFactors explanation={explanation()} />);
    const rows = screen.getAllByTestId("shap-row");
    expect(rows).toHaveLength(3);
    expect(rows[0]).toHaveTextContent("Transactions in last hour");
    expect(rows[0]).toHaveTextContent("+52.4%");
    expect(rows[2]).toHaveTextContent("-8.4%");
    expect(screen.queryByText("Hour of day (UTC)")).not.toBeInTheDocument();
  });
  it("ShapFactors copes with no data", () => {
    render(<ShapFactors explanation={null} />);
    expect(screen.getByText("No explanation available.")).toBeInTheDocument();
  });
  it("RuleMatches lists rule codes with points", () => {
    render(<RuleMatches matches={assessment().ruleMatches} />);
    expect(screen.getByText("HIGH_AMOUNT")).toBeInTheDocument();
    expect(screen.getByText("+25")).toBeInTheDocument();
    render(<RuleMatches matches={[]} />);
    expect(screen.getByText("No rules matched this transaction.")).toBeInTheDocument();
  });
  it("AssessmentSummary states clearly when ML was not used", () => {
    const { rerender } = render(<AssessmentSummary assessment={assessment()} />);
    expect(screen.getByText(/91.0% \(model v1.0.0\)/)).toBeInTheDocument();
    rerender(<AssessmentSummary assessment={assessment({ mlProbability: null, mlAvailable: false })} />);
    expect(screen.getByText(/Not available \(rules only\)/)).toBeInTheDocument();
  });
});

describe("hooks", () => {
  it("useAsync goes loading -> data", async () => {
    const { result } = renderHook(() => useAsync(() => Promise.resolve({ ok: 1 }), []));
    expect(result.current.loading).toBe(true);
    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.data).toEqual({ ok: 1 });
    expect(result.current.error).toBeNull();
  });
  it("useAsync converts failures into a friendly error", async () => {
    const { result } = renderHook(() => useAsync(() => Promise.reject({ response: { status: 404, data: { message: "Gone" } } }), []));
    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.error).toMatchObject({ status: 404, message: "Gone" });
    expect(result.current.data).toBeNull();
  });
  it("useAsync ignores a slow response that was overtaken by a newer request", async () => {
    let resolveSlow;
    const calls = [new Promise((r) => { resolveSlow = r; }), Promise.resolve("fresh")];
    let i = 0;
    const { result } = renderHook(() => useAsync(() => calls[i++], []));
    await act(async () => { await result.current.reload(); });
    expect(result.current.data).toBe("fresh");
    await act(async () => { resolveSlow("stale"); });
    expect(result.current.data).toBe("fresh");
  });
  it("useAsync can wait for a condition (immediate: false) and reload on demand", async () => {
    const fn = vi.fn().mockResolvedValue(7);
    const { result } = renderHook(() => useAsync(fn, [], { immediate: false }));
    expect(fn).not.toHaveBeenCalled();
    await act(async () => { await result.current.reload(); });
    expect(result.current.data).toBe(7);
  });
  it("useDebounce delays changes", () => {
    vi.useFakeTimers();
    const { result, rerender } = renderHook(({ v }) => useDebounce(v, 300), { initialProps: { v: "a" } });
    rerender({ v: "ab" });
    expect(result.current).toBe("a");
    act(() => { vi.advanceTimersByTime(310); });
    expect(result.current).toBe("ab");
  });
});
