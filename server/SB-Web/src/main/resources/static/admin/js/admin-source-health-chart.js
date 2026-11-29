/*
 * 출처 상태 14일 그래프 (#167): [data-source-health-chart] 카드 안 표 행([data-source-health-day])을 읽어 Chart.js 로 그림
 * 막대: 새 글·수집 실패·못 읽은 항목, 선: 평소 기대 건수. 색은 AdminChartTheme (SOURCE_* key), 테마를 바꾸면 다시 그림
 * 표는 그대로 두어 그래프를 못 그려도 값이 보임
 */
(function () {
    'use strict';

    const BAR_END_RADIUS_PIXELS = 4;
    const MAXIMUM_BAR_THICKNESS_PIXELS = 18;
    const EXPECTED_LINE_DASH = [6, 4];
    // 줄 정의: key(색), 이름, 행 data 속성, 모양
    const SERIES = [
        { key: 'SOURCE_NEW', label: '새 글', attribute: 'newCount', type: 'bar' },
        { key: 'SOURCE_EXPECTED', label: '평소 기대', attribute: 'expectedCount', type: 'line' },
        { key: 'SOURCE_FAILURE', label: '수집 실패', attribute: 'failureCount', type: 'bar' },
        { key: 'SOURCE_REJECTED', label: '못 읽은 항목', attribute: 'rejectedCount', type: 'bar' }
    ];

    function readRows(card) {
        return Array.from(card.querySelectorAll('[data-source-health-day]')).map(row => row.dataset);
    }

    function datasetsOf(rows) {
        return SERIES.map(series => {
            const color = window.AdminChartTheme.seriesColorOf(series.key);
            const dataset = {
                type: series.type,
                label: series.label,
                data: rows.map(row => Number(row[series.attribute])),
                backgroundColor: color,
                borderColor: color
            };
            if (series.type === 'line') {
                return { ...dataset, borderDash: EXPECTED_LINE_DASH, pointRadius: 2, tension: 0.2, fill: false, order: 0 };
            }
            return { ...dataset, borderRadius: BAR_END_RADIUS_PIXELS, maxBarThickness: MAXIMUM_BAR_THICKNESS_PIXELS, order: 1 };
        });
    }

    function draw(card, existingChart) {
        if (existingChart) existingChart.destroy();
        const rows = readRows(card);
        const ink = window.AdminChartTheme.readThemeInk();
        return new window.Chart(card.querySelector('canvas'), {
            data: { labels: rows.map(row => row.dateLabel), datasets: datasetsOf(rows) },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                interaction: { mode: 'index', intersect: false },
                plugins: { legend: { labels: { color: ink.text, boxWidth: 10, boxHeight: 10 } } },
                scales: {
                    x: { ticks: { color: ink.axisText }, grid: { display: false } },
                    y: { beginAtZero: true, ticks: { color: ink.axisText, precision: 0 }, grid: { color: ink.gridLine } }
                }
            }
        });
    }

    document.addEventListener('DOMContentLoaded', () => {
        if (!window.Chart || !window.AdminChartTheme) return;
        document.querySelectorAll('[data-source-health-chart]').forEach(card => {
            let chart = draw(card, null);
            // 테마 전환(data-theme 바뀜) > 색 다시
            new MutationObserver(() => { chart = draw(card, chart); })
                .observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
        });
    });
})();
