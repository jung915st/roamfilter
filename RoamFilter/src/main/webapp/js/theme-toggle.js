(function () {
    var saved = localStorage.getItem('roamfilter-theme');
    if (saved) {
        document.documentElement.dataset.theme = saved;
    }

    document.addEventListener('DOMContentLoaded', function () {
        var btn = document.getElementById('themeToggle');
        if (!btn) return;
        btn.addEventListener('click', function () {
            var html = document.documentElement;
            var current = html.dataset.theme
                || (window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
            var next = current === 'dark' ? 'light' : 'dark';
            html.dataset.theme = next;
            localStorage.setItem('roamfilter-theme', next);
        });
    });
}());
