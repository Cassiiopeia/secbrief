// 시큐브리프 소개 사이트 연출: 머리 줄 배경, 스크롤 등장, 사용 흐름 폰 화면 교체 (없어도 내용은 다 보임)
(function () {
  var root = document.documentElement;
  root.classList.add("has-js");

  // 머리 줄: 조금 내리면 어두운 유리 배경
  var header = document.querySelector("[data-header]");
  function updateHeader() {
    if (header) header.classList.toggle("is-scrolled", window.scrollY > 24);
  }
  updateHeader();
  window.addEventListener("scroll", updateHeader, { passive: true });

  if (!("IntersectionObserver" in window)) {
    document.querySelectorAll(".reveal").forEach(function (element) { element.classList.add("is-visible"); });
    return;
  }

  // 스크롤 등장 (한 번 보이면 그대로)
  var revealObserver = new IntersectionObserver(function (entries) {
    entries.forEach(function (entry) {
      if (entry.isIntersecting) {
        entry.target.classList.add("is-visible");
        revealObserver.unobserve(entry.target);
      }
    });
  }, { rootMargin: "0px 0px -8% 0px" });
  document.querySelectorAll(".reveal").forEach(function (element) { revealObserver.observe(element); });

  // 사용 흐름: 화면 가운데 온 단계 > 고정 폰 화면 교체
  var steps = document.querySelectorAll(".story-step");
  var shots = document.querySelectorAll(".phone-story img");
  if (steps.length && shots.length) {
    var stepObserver = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (!entry.isIntersecting) return;
        var shotName = entry.target.getAttribute("data-step");
        steps.forEach(function (step) { step.classList.toggle("is-active", step === entry.target); });
        shots.forEach(function (shot) { shot.classList.toggle("is-active", shot.getAttribute("data-shot") === shotName); });
      });
    }, { rootMargin: "-45% 0px -45% 0px" });
    steps.forEach(function (step) { stepObserver.observe(step); });
  }
})();
