-- Last TOTP time step accepted for this user, so the same 6-digit code can't be replayed (audit H-7)
ALTER TABLE users ADD COLUMN totp_last_used_step BIGINT;
