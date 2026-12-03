export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
}

export interface User {
  id: string;
  email: string;
  displayName: string;
  role: 'USER' | 'ADMIN';
  createdAt: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  displayName: string;
}
