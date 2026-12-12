/**
 * User domain barrel export
 */

export type {
  User,
  UserRole,
  UserProfile,
  UserPreferences,
  UserStats,
  PriceRange,
  NotificationPreferences,
} from './user.types'

export {
  registerUserSchema,
  loginUserSchema,
} from './user.validators'

export type {
  RegisterUserInput,
  LoginUserInput,
} from './user.validators'

export {
  mapUserFromDto,
  mapUserToDto,
  mapUserProfileFromDto,
} from './user.mappers'

