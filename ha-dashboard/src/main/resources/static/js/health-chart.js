const canvas = document.getElementById("chart");
if (canvas) {
  // Chart.js 2 のサイズ監視用スタイルは layout の chart.min.css から配信する。
  Chart.platform.disableCSSInjection = true;
  const points = Array.from(canvas.querySelectorAll("[data-label]"), row => row.dataset);
  const isTop = canvas.classList.contains("dashboard-chart");
  const mobile = window.matchMedia("(max-width: 767.98px)");
  const showDates = !isTop || !mobile.matches;
  const datasets = [
    ["weight", "体重", "rgb(142, 0, 204)"],
    ["bmi", "BMI", "rgb(239, 117, 188)"],
    ["standardWeight", "標準体重", "rgb(255, 94, 25)"]
  ].map(([field, label, borderColor]) => ({
    label, borderColor, fill: false, lineTension: 0,
    borderWidth: isTop ? 4 : 3,
    pointHoverBackgroundColor: "rgb(255, 0, 0)",
    data: points.map(point => point[field] == null ? null : Number(point[field]))
  }));
  const chart = new Chart(canvas, {
    type: "line",
    data: { labels: points.map(point => point.label), datasets },
    options: {
      responsive: true,
      scales: { xAxes: [{ ticks: { display: showDates }, gridLines: { drawTicks: showDates } }] }
    }
  });
  if (isTop) {
    const updateAxis = function () {
      const axis = chart.options.scales.xAxes[0];
      axis.ticks.display = !mobile.matches;
      axis.gridLines.drawTicks = !mobile.matches;
      chart.update();
    };
    if (mobile.addEventListener) mobile.addEventListener("change", updateAxis);
    else mobile.addListener(updateAxis);
  }
}
