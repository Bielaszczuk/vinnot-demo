import { z } from 'zod'

/*
 * Validation messages are i18n keys (plain strings, no i18n dependency here): the
 * presentation layer translates them where the error is rendered.
 */

const USERNAME_PATTERN = /^[a-z0-9](?:[a-z0-9._-]{1,38}[a-z0-9])$/

export const usernameSchema = z.string()
  .trim()
  .toLowerCase()
  .min(3, 'auth.usernameMinLength')
  .max(40, 'auth.usernameMaxLength')
  .regex(USERNAME_PATTERN, 'auth.usernameInvalid')

/** Password policy shared by registration, reset and change (backend `Password` value object). */
export const passwordPolicySchema = z.string()
  .min(8, 'auth.passwordMinLength')
  .regex(/[A-Z]/, 'auth.passwordUppercase')
  .regex(/[a-z]/, 'auth.passwordLowercase')
  .regex(/[0-9]/, 'auth.passwordNumber')

/**
 * User registration schema
 */
export const registerUserSchema = z.object({
  username: usernameSchema,
  email: z.string().email('auth.invalidEmail'),
  password: passwordPolicySchema,
  confirmPassword: z.string(),
  firstName: z.string().min(1, 'auth.firstNameRequired').max(100, 'auth.nameTooLong'),
  lastName: z.string().min(1, 'auth.lastNameRequired').max(100, 'auth.lastNameTooLong'),
}).refine((data) => data.password === data.confirmPassword, {
  message: 'auth.passwordsMismatch',
  path: ['confirmPassword'],
})

/**
 * User login schema
 */
export const loginUserSchema = z.object({
  email: z.string().email('auth.invalidEmail'),
  password: z.string().min(1, 'auth.passwordRequired'),
})

export const emailActionSchema = z.object({
  email: z.string().email('auth.invalidEmail'),
})

export const resetPasswordSchema = z.object({
  password: passwordPolicySchema,
  confirmPassword: z.string(),
}).refine((data) => data.password === data.confirmPassword, {
  message: 'auth.passwordsMismatch',
  path: ['confirmPassword'],
})

export type RegisterUserInput = z.infer<typeof registerUserSchema>
export type LoginUserInput = z.infer<typeof loginUserSchema>
export type EmailActionInput = z.infer<typeof emailActionSchema>
export type ResetPasswordInput = z.infer<typeof resetPasswordSchema>
