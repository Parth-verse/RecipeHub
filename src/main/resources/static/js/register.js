/**
 * register.js - CSRF-protected user registration handler
 */

document.addEventListener('DOMContentLoaded', () => {
    const registerForm = document.getElementById('register-form');
    if (registerForm) {
        registerForm.addEventListener('submit', handleRegisterSubmit);
    }
});

async function handleRegisterSubmit(e) {
    e.preventDefault();
    const name = document.getElementById('name').value.trim();
    const email = document.getElementById('email').value.trim();
    const password = document.getElementById('password').value;
    const role = document.getElementById('role').value;

    if (!name || name.length < 2) {
        showAlert('register-alert', 'Name must be at least 2 characters.', 'error');
        return;
    }
    if (!email) {
        showAlert('register-alert', 'Please enter a valid email address.', 'error');
        return;
    }
    if (!password || password.length < 8) {
        showAlert('register-alert', 'Password must be at least 8 characters.', 'error');
        return;
    }

    try {
        const response = await apiFetch('/api/auth/register', {
            method: 'POST',
            body: JSON.stringify({ name, email, password, role })
        });

        const data = await response.json();

        if (response.ok) {
            showAlert('register-alert', 'Registration successful! Redirecting to login...', 'success');
            setTimeout(() => {
                window.location.href = 'login.html';
            }, 1000);
        } else {
            showAlert('register-alert', data.message || 'Registration failed.', 'error');
        }
    } catch (err) {
        console.error('Registration error:', err);
        showAlert('register-alert', 'Network error. Please try again.', 'error');
    }
}
