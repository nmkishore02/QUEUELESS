import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import * as authApi from '../api/auth.js';
import { errorMessage, fieldErrors } from '../api/client.js';
import AuthLayout from '../components/AuthLayout.jsx';
import FormField from '../components/FormField.jsx';
import { useToast } from '../context/ToastContext.jsx';
import { validateRegistration } from '../utils/validation.js';

const EMPTY_FORM = { fullName: '', email: '', phone: '', password: '', confirmPassword: '' };

export default function RegisterPage() {
  const toast = useToast();
  const navigate = useNavigate();

  const [form, setForm] = useState(EMPTY_FORM);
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
    event.preventDefault();
    const found = validateRegistration(form);
    setErrors(found);
    if (Object.keys(found).length > 0) {
      return;
    }
    setSubmitting(true);
    try {
      const email = form.email.trim();
      await authApi.register({
        fullName: form.fullName.trim(),
        email,
        phone: form.phone.trim() || null,
        password: form.password,
      });
      toast.success('Account created. Please log in.');
      navigate('/login', { replace: true, state: { email } });
    } catch (error) {
      // The server is the final judge: show its field messages next to the
      // fields, and anything else (such as "email already exists") on top.
      const serverFields = fieldErrors(error);
      if (Object.keys(serverFields).length > 0) {
        setErrors(serverFields);
      } else {
        setFormError(errorMessage(error));
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout title="Create your account" subtitle="It takes less than a minute."
                footer={<>Already registered? <Link to="/login" data-testid="login-link">Log in</Link></>}>
      <form onSubmit={handleSubmit} noValidate data-testid="register-form">
        {formError && <div className="form-error" role="alert" data-testid="register-error">{formError}</div>}
        <FormField label="Full name" name="fullName" value={form.fullName} onChange={handleChange}
                   error={errors.fullName} testId="register-fullname" autoComplete="name" />
        <FormField label="Email" name="email" type="email" value={form.email} onChange={handleChange}
                   error={errors.email} testId="register-email" autoComplete="email"
                   placeholder="you@example.com" />
        <FormField label="Phone" name="phone" type="tel" value={form.phone} onChange={handleChange}
                   error={errors.phone} testId="register-phone" autoComplete="tel" optional
                   hint="10 digits, no spaces" />
        <FormField label="Password" name="password" type="password" value={form.password} onChange={handleChange}
                   error={errors.password} testId="register-password" autoComplete="new-password"
                   hint="At least 8 characters, with a letter and a digit" />
        <FormField label="Confirm password" name="confirmPassword" type="password" value={form.confirmPassword}
                   onChange={handleChange} error={errors.confirmPassword} testId="register-confirm"
                   autoComplete="new-password" />
        <button type="submit" className="btn btn-primary btn-block" disabled={submitting} data-testid="register-submit">
          {submitting ? 'Creating account…' : 'Create account'}
        </button>
      </form>
    </AuthLayout>
  );
}
