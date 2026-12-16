const KEY = "fn.density";

export function getDensity() {
  return localStorage.getItem(KEY) === "compact" ? "compact" : "comfortable";
}

export function setDensity(density) {
  localStorage.setItem(KEY, density);
  applyDensity(density);
}

export function applyDensity(density = getDensity()) {
  document.body.dataset.density = density;
}
