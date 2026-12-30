// Client-side checks mirror the backend's rules so the user gets instant
// feedback. The backend still validates everything: these can be bypassed.

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function validateLogin({ email, password }) {
  const errors = {};
  if (!email.trim()) {
    errors.email = 'Email is required';
  } else if (!EMAIL_PATTERN.test(email.trim())) {
    errors.email = 'Enter a valid email address';
  }
  if (!password) {
    errors.password = 'Password is required';
  }
  return errors;
}

export function validateRegistration({ fullName, email, phone, password, confirmPassword }) {
  const errors = {};
  const name = fullName.trim();
  if (!name) {
    errors.fullName = 'Full name is required';
  } else if (name.length < 2 || name.length > 100) {
    errors.fullName = 'Full name must be 2 to 100 characters';
  }
  if (!email.trim()) {
    errors.email = 'Email is required';
  } else if (!EMAIL_PATTERN.test(email.trim())) {
    errors.email = 'Enter a valid email address';
  }
  if (phone.trim() && !/^[0-9]{10}$/.test(phone.trim())) {
    errors.phone = 'Phone must be exactly 10 digits';
  }
  if (!password) {
    errors.password = 'Password is required';
  } else if (password.length < 8 || password.length > 72) {
    errors.password = 'Password must be 8 to 72 characters';
  } else if (!/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) {
    errors.password = 'Password must contain at least one letter and one digit';
  }
  if (!confirmPassword) {
    errors.confirmPassword = 'Please confirm your password';
  } else if (password !== confirmPassword) {
    errors.confirmPassword = 'Passwords do not match';
  }
  return errors;
}
