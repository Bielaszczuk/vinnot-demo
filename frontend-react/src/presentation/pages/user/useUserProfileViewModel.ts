import { isInternationalPhoneInput } from '@domain/user/contactPhone'
import { useState, useCallback, useRef, type DragEvent, type ChangeEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '@hooks/useAuth'
import { useToast } from '@hooks/useToast'
import { useUserStats } from '@hooks/queries/user/useUserStats'
import { useMyPoints } from '@hooks/queries/user/useMyPoints'
import { useUpdateProfile } from '@hooks/queries/user/useUpdateProfile'
import { useUploadAvatar } from '@hooks/queries/user/useUploadAvatar'
import { usePendingImageCrop } from '@hooks/usePendingImageCrop'
import { useChangePassword } from '@hooks/queries/user/useChangePassword'
import { useRequestPasswordSetup } from '@hooks/queries/user/useRequestPasswordSetup'
import { useDeactivateAccount } from '@hooks/queries/user/useDeactivateAccount'
import { useDeleteAccount } from '@hooks/queries/user/useDeleteAccount'
import { useRequestEmailChange } from '@hooks/queries/user/useRequestEmailChange'
import { emailChangeErrorMessage } from '@presentation/feedback/emailChangeErrorMessage'
import { profileUpdateErrorMessage } from '@presentation/feedback/profileUpdateErrorMessage'
import { apiErrorMessage } from '@presentation/feedback/apiErrorMessage'
import { useConfirm } from '@hooks/useConfirm'
import { useAuthStore } from '@stores/auth.store'
import { passwordPolicySchema, usernameSchema } from '@domain/user/user.validators'
import { normalizeError } from '@shared/utils/apiError'
import { socialAuthService } from '@services/socialAuth.service'
import { isIdentityConfirmationCancelled } from '@services/reauthentication.service'
import { useQueryClient } from '@tanstack/react-query'

export type TabKey = 'profile' | 'stats' | 'security' | 'notifications' | 'account'

const TAB_KEYS: readonly TabKey[] = ['profile', 'stats', 'security', 'notifications', 'account']

function isTabKey(value: string | null): value is TabKey {
  return TAB_KEYS.includes(value as TabKey)
}

export function useUserProfileViewModel() {
  const { t, i18n } = useTranslation()
  const navigate = useNavigate()
  const { user, isAuthenticated, logout } = useAuth()
  const { addToast } = useToast()
  const { confirm } = useConfirm()
  const clearSession = useAuthStore((state) => state.clearSession)
  const queryClient = useQueryClient()

  const [searchParams, setSearchParams] = useSearchParams()
  // The URL (`?tab=`) holds the open tab: links open one directly (notifications from an unsubscribe link)
  // and reload, share or Back keep it.
  const requestedTab = searchParams.get('tab')
  const activeTab: TabKey = isTabKey(requestedTab) ? requestedTab : 'profile'
  const setActiveTab = useCallback((tab: TabKey) => {
    setSearchParams((current) => {
      const next = new URLSearchParams(current)
      next.set('tab', tab)
      return next
    }, { replace: true })
  }, [setSearchParams])
  const [profileUsername, setProfileUsername] = useState(() => user?.username || '')
  const [profileFirstName, setProfileFirstName] = useState(() => user?.firstName || '')
  const [profilePhone, setProfilePhone] = useState(() => user?.phoneNumber || '')
  const [profileLastName, setProfileLastName] = useState(() => user?.lastName || '')
  const [profileAvatarUrl, setProfileAvatarUrl] = useState(() => user?.avatar || '')
  const [avatarPreview, setAvatarPreview] = useState<string | null>(null)
  const [isDraggingOver, setIsDraggingOver] = useState(false)
  const [showPasswordForm, setShowPasswordForm] = useState(false)
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [newEmail, setNewEmail] = useState('')

  const fileInputRef = useRef<HTMLInputElement>(null)
  const deletionInFlight = useRef(false)

  const { data: stats, isLoading: loadingStats } = useUserStats(isAuthenticated)
  const pointsQuery = useMyPoints(isAuthenticated)
  const updateProfileMutation = useUpdateProfile()
  const uploadAvatarMutation = useUploadAvatar()
  const avatarCrop = usePendingImageCrop()
  const openAvatarCrop = avatarCrop.open
  const closeAvatarCrop = avatarCrop.close
  const changePasswordMutation = useChangePassword()
  const requestPasswordSetupMutation = useRequestPasswordSetup()
  const deactivateAccountMutation = useDeactivateAccount()
  const deleteAccountMutation = useDeleteAccount()
  const requestEmailChangeMutation = useRequestEmailChange()

  const displayAvatar = avatarPreview || profileAvatarUrl || user?.avatar || null

  const tabs: { key: TabKey; label: string; icon: string }[] = [
    { key: 'profile', label: t('profile.tabs.profile'), icon: 'user' },
    { key: 'stats', label: t('profile.tabs.stats'), icon: 'chart' },
    { key: 'security', label: t('profile.tabs.security'), icon: 'shield' },
    { key: 'notifications', label: t('profile.tabs.notifications'), icon: 'bell' },
    { key: 'account', label: t('profile.tabs.account'), icon: 'settings' },
  ]

  const handleSaveProfile = useCallback(async () => {
    if (profilePhone.trim() && !isInternationalPhoneInput(profilePhone)) {
      addToast({ type: 'warning', message: t('contactPhone.invalid') })
      return
    }
    const usernameResult = usernameSchema.safeParse(profileUsername)
    if (!usernameResult.success) {
      // The rule that failed (length or allowed characters), not always the length.
      addToast({ type: 'warning', message: t(usernameResult.error.issues[0]!.message) })
      return
    }
    if (!profileFirstName.trim()) {
      addToast({ type: 'warning', message: t('auth.firstNameRequired') })
      return
    }
    try {
      const updatedUser = await updateProfileMutation.mutateAsync({
        username: usernameResult.data,
        firstName: profileFirstName.trim(),
        lastName: profileLastName.trim(),
        phoneNumber: profilePhone.trim(),
      })
      // Show what was saved (the username is stored trimmed and in lowercase).
      setProfileUsername(updatedUser.username)
      setProfileFirstName(updatedUser.firstName)
      setProfileLastName(updatedUser.lastName)
      setProfilePhone(updatedUser.phoneNumber ?? '')
      addToast({ type: 'success', message: t('profile.toastProfileUpdated') })
    } catch (error) {
      addToast({ type: 'error', message: profileUpdateErrorMessage(error, t) })
    }
  }, [
    profileUsername,
    profileFirstName,
    profileLastName,
    profilePhone,
    updateProfileMutation,
    addToast,
    t,
  ])

  /** A picked photo is checked, then framed in the crop dialog before anything is uploaded. */
  const handleFileUpload = useCallback((file: File) => {
    const allowedTypes = ['image/jpeg', 'image/png', 'image/gif', 'image/webp']
    if (!allowedTypes.includes(file.type)) {
      addToast({ type: 'error', message: t('profile.toastInvalidFormat') })
      return
    }
    if (file.size > 5 * 1024 * 1024) {
      addToast({ type: 'error', message: t('profile.toastFileTooLarge') })
      return
    }
    openAvatarCrop(file)
  }, [openAvatarCrop, addToast, t])

  /** Uploads the framed photo the user confirmed. */
  const confirmAvatarCrop = useCallback(async (file: File) => {
    closeAvatarCrop()
    const reader = new FileReader()
    reader.onload = (e) => {
      setAvatarPreview(e.target?.result as string)
    }
    reader.readAsDataURL(file)

    try {
      const avatarUrl = await uploadAvatarMutation.mutateAsync(file)
      setProfileAvatarUrl(avatarUrl)
      setAvatarPreview(null)
      addToast({ type: 'success', message: t('profile.toastAvatarUpdated') })
    } catch {
      setAvatarPreview(null)
      addToast({ type: 'error', message: t('profile.toastAvatarError') })
    }
  }, [closeAvatarCrop, uploadAvatarMutation, addToast, t])

  const onFileInputChange = useCallback((event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    if (file) handleFileUpload(file)
    event.target.value = ''
  }, [handleFileUpload])

  const onDrop = useCallback((event: DragEvent<HTMLDivElement>) => {
    event.preventDefault()
    setIsDraggingOver(false)
    const file = event.dataTransfer?.files?.[0]
    if (file) handleFileUpload(file)
  }, [handleFileUpload])

  const onDragOver = useCallback((event: DragEvent<HTMLDivElement>) => {
    event.preventDefault()
    setIsDraggingOver(true)
  }, [])

  const onDragLeave = useCallback(() => {
    setIsDraggingOver(false)
  }, [])

  const triggerFileInput = useCallback(() => {
    fileInputRef.current?.click()
  }, [])

  const handleChangePassword = useCallback(async () => {
    if (!currentPassword || !newPassword) {
      addToast({ type: 'warning', message: t('profile.toastPasswordFieldsRequired') })
      return
    }
    if (newPassword !== confirmPassword) {
      addToast({ type: 'warning', message: t('profile.toastPasswordMismatch') })
      return
    }
    // Same policy as registration and reset, so the backend never answers WEAK_PASSWORD for a typo we can catch.
    const policy = passwordPolicySchema.safeParse(newPassword)
    if (!policy.success) {
      addToast({ type: 'warning', message: t(policy.error.issues[0]!.message) })
      return
    }

    try {
      await changePasswordMutation.mutateAsync({
        currentPassword,
        newPassword,
      })
    } catch (error) {
      const { code } = normalizeError(error)
      const message = code === 'E2001'
        ? t('profile.toastPasswordError')
        : code === 'WEAK_PASSWORD'
          ? t('auth.passwordHint')
          : apiErrorMessage(error, t, 'profile.toastPasswordChangeFailed')
      addToast({ type: 'error', message })
      return
    }
    // Changing the password ends every session, this one included: say so and sign in again.
    setCurrentPassword('')
    setNewPassword('')
    setConfirmPassword('')
    setShowPasswordForm(false)
    addToast({ type: 'success', message: t('profile.toastPasswordChanged') })
    await logout()
    navigate('/login', { replace: true })
  }, [
    currentPassword,
    newPassword,
    confirmPassword,
    changePasswordMutation,
    addToast,
    t,
    logout,
    navigate,
  ])

  const handleRequestPasswordSetup = useCallback(async () => {
    if (!user?.email) return

    try {
      await requestPasswordSetupMutation.mutateAsync(user.email)
      addToast({ type: 'success', message: t('profile.toastPasswordSetupSent') })
    } catch (error) {
      addToast({
        type: 'error',
        message: apiErrorMessage(error, t, 'profile.toastPasswordSetupError'),
      })
    }
  }, [user?.email, requestPasswordSetupMutation, addToast, t])

  const handleDeactivateAccount = useCallback(async () => {
    const confirmed = await confirm({
      title: t('profile.deactivateAccountConfirmTitle'),
      message: t('profile.deactivateAccountConfirmMessage'),
      confirmLabel: t('profile.deactivateAccount'),
      cancelLabel: t('common.cancel'),
      variant: 'danger',
    })
    if (!confirmed) return

    try {
      await deactivateAccountMutation.mutateAsync()
      clearSession({ byUser: true })
      addToast({ type: 'success', message: t('profile.toastAccountDeactivated') })
      navigate('/', { replace: true })
    } catch (error) {
      if (isIdentityConfirmationCancelled(error)) return
      addToast({
        type: 'error',
        message: apiErrorMessage(error, t, 'profile.toastAccountDeactivationError'),
      })
    }
  }, [
    confirm,
    t,
    deactivateAccountMutation,
    clearSession,
    addToast,
    navigate,
  ])

  const handleRequestEmailChange = useCallback(async () => {
    const normalizedEmail = newEmail.trim().toLowerCase()
    if (!normalizedEmail || !normalizedEmail.includes('@')) {
      addToast({ type: 'warning', message: t('profile.emailChangeInvalid') })
      return
    }
    if (normalizedEmail === user?.email.toLowerCase()) {
      addToast({ type: 'warning', message: t('profile.emailChangeSame') })
      return
    }

    try {
      await requestEmailChangeMutation.mutateAsync(normalizedEmail)
      setNewEmail('')
      addToast({ type: 'success', message: t('profile.toastEmailChangeRequested') })
    } catch (error) {
      addToast({
        type: 'error',
        message: emailChangeErrorMessage(error, t),
      })
    }
  }, [newEmail, user?.email, requestEmailChangeMutation, addToast, t])

  const handleDeleteAccount = useCallback(async () => {
    if (deletionInFlight.current) return
    deletionInFlight.current = true
    try {
      const confirmed = await confirm({
        title: t('profile.deleteAccountConfirmTitle'),
        message: t('profile.deleteAccountConfirmMessage'),
        confirmLabel: t('profile.deleteAccount'),
        cancelLabel: t('common.cancel'),
        variant: 'danger',
        typedConfirmation: {
          phrase: t('profile.deleteAccountPhrase'),
          label: t('profile.deleteAccountTypePhrase', { phrase: t('profile.deleteAccountPhrase') }),
        },
      })
      if (!confirmed) return

      const appleCredential = user?.socialProviders.includes('APPLE')
        ? await socialAuthService.acquireAppleAccountDeletionCredential()
        : undefined
      await deleteAccountMutation.mutateAsync(appleCredential)
      queryClient.clear()
      clearSession({ byUser: true })
      addToast({ type: 'success', message: t('profile.toastAccountDeleted') })
      navigate('/', { replace: true })
    } catch (error) {
      // Closing the identity confirmation is a choice, not a failure.
      if (isIdentityConfirmationCancelled(error)) return
      addToast({
        type: 'error',
        message: apiErrorMessage(error, t, 'profile.toastAccountDeletionError'),
      })
    } finally {
      deletionInFlight.current = false
    }
  }, [
    confirm,
    t,
    user?.socialProviders,
    deleteAccountMutation,
    queryClient,
    clearSession,
    navigate,
    addToast,
  ])

  return {
    t,
    i18n,
    user,
    activeTab,
    setActiveTab,
    profileUsername,
    setProfileUsername,
    profileFirstName,
    setProfileFirstName,
    profileLastName,
    setProfileLastName,
    profilePhone,
    setProfilePhone,
    displayAvatar,
    /** Photo being framed before upload, if any. */
    avatarCrop: avatarCrop.pending,
    confirmAvatarCrop,
    cancelAvatarCrop: closeAvatarCrop,
    isDraggingOver,
    showPasswordForm,
    setShowPasswordForm,
    currentPassword,
    setCurrentPassword,
    newPassword,
    setNewPassword,
    confirmPassword,
    setConfirmPassword,
    newEmail,
    setNewEmail,
    fileInputRef,
    loadingStats,
    stats,
    /** Points and seal for the header; `undefined` while loading or when unavailable. */
    points: pointsQuery.data,
    loadingPoints: isAuthenticated && pointsQuery.isPending,
    updateProfileMutation,
    uploadAvatarMutation,
    changePasswordMutation,
    requestPasswordSetupMutation,
    deactivateAccountMutation,
    deleteAccountMutation,
    requestEmailChangeMutation,
    tabs,
    triggerFileInput,
    onDrop,
    onDragOver,
    onDragLeave,
    onFileInputChange,
    handleSaveProfile,
    handleChangePassword,
    handleRequestPasswordSetup,
    handleDeactivateAccount,
    handleDeleteAccount,
    handleRequestEmailChange,
  }
}

export type UserProfileViewModel = ReturnType<typeof useUserProfileViewModel>
