/**
 * login.js - CSRF-protected session authentication handler
 */

document.addEventListener('DOMContentLoaded', () => {
    const params = new URLSearchParams(window.location.search);
    if (params.get('expired') === 'true') {
        showAlert('login-alert', 'Your session expired. Please log in again.', 'error');
    }

    const loginForm = document.getElementById('login-form');
    if (loginForm) {
        loginForm.addEventListener('submit', handleLoginSubmit);
    }
});

async function handleLoginSubmit(e) {
    e.preventDefault();
    const email = document.getElementById('email').value.trim();
    const password = document.getElementById('password').value;

    if (!email || !password) {
        showAlert('login-alert', 'Please enter both email and password.', 'error');
        return;
    }

    try {
        const response = await apiFetch('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({ email, password })
        });

        const data = await response.json();

        if (response.ok) {
            showAlert('login-alert', 'Login successful! Redirecting...', 'success');
            setTimeout(() => {
                if (data.role === 'ADMIN') {
                    window.location.href = 'admin.html';
                } else if (data.role === 'CONTRIBUTOR') {
                    window.location.href = 'my-recipes.html';
                } else {
                    window.location.href = 'recipes.html';
                }
            }, 600);
        } else {
            showAlert('login-alert', data.message || 'Invalid email or password', 'error');
        }
    } catch (err) {
        console.error('Login error:', err);
        showAlert('login-alert', 'Network error. Please try again.', 'error');
    }
}
