import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { homeFor } from '../App.jsx';
import { errorMessage } from '../api/client.js';
import AuthLayout from '../components/AuthLayout.jsx';
import FormField from '../components/FormField.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { validateLogin } from '../utils/validation.js';

export default function LoginPage() {
  const { login } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  // Pre-fill the email after a successful registration.
  const [form, setForm] = useState({ email: location.state?.email ?? '', password: '' });
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  function handleChange(event) {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
    setErrors((current) => ({ ...current, [name]: undefined }));
    setFormError('');
  }

  async function handleSubmit(event) {
    event.preventDefault();   // stop the browser's own full-page form submit
    const found = validateLogin(form);
    setErrors(found);
    if (Object.keys(found).length > 0) {
      return;
    }
    setSubmitting(true);
    try {
      const user = await login(form.email.trim(), form.password);
      toast.success(`Welcome, ${user.fullName}`);
      navigate(homeFor(user), { replace: true });
    } catch (error) {
      setFormError(errorMessage(error));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout title="Log in" subtitle="Enter your details to see your queue."
                footer={<>New here? <Link to="/register" data-testid="register-link">Create an account</Link></>}>
      <form onSubmit={handleSubmit} noValidate data-testid="login-form">
        {formError && <div className="form-error" role="alert" data-testid="login-error">{formError}</div>}
        <FormField label="Email" name="email" type="email" value={form.email} onChange={handleChange}
                   error={errors.email} testId="login-email" autoComplete="username"
                   placeholder="you@example.com" />
        <FormField label="Password" name="password" type="password" value={form.password} onChange={handleChange}
                   error={errors.password} testId="login-password" autoComplete="current-password" />
        <button type="submit" className="btn btn-primary btn-block" disabled={submitting} data-testid="login-submit">
          {submitting ? 'Logging in…' : 'Log in'}
        </button>
      </form>
    </AuthLayout>
  );
}
