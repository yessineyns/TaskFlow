/**
 * Only follow returnUrl inside this app. "//evil.com" or "https://evil.com" would otherwise
 * turn the login page into an open redirect.
 */
export function safeReturnUrl(returnUrl: string | null | undefined): string {
  if (
    returnUrl &&
    returnUrl.startsWith('/') &&
    !returnUrl.startsWith('//') &&
    !returnUrl.startsWith('/\\')
  ) {
    return returnUrl;
  }
  return '/dashboard';
}
