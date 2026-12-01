(function () {
    var form = document.getElementById('login-form');
    var pw = document.getElementById('password');
    var toggle = document.getElementById('toggle-pw');
    var btn = document.getElementById('login-btn');

    toggle.addEventListener('click', function () {
        var show = pw.type === 'password';
        pw.type = show ? 'text' : 'password';
        toggle.textContent = show ? 'Hide' : 'Show';
        toggle.setAttribute('aria-pressed', show);
    });

    form.addEventListener('submit', function () {
        btn.disabled = true;
        btn.textContent = 'Signing in\u2026';
    });

    window.addEventListener('pageshow', function () {
        btn.disabled = false;
        btn.textContent = 'Sign in';
    });
})();