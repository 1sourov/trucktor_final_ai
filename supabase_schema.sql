-- =========================================================
-- TRACTOR BONDHU (ট্রাক্টর বন্ধু) — Supabase PostgreSQL Schema
-- =========================================================
-- Instructions:
-- 1. Open your Supabase Dashboard -> Authentication -> Providers -> Phone:
--    - Enable Phone provider
--    - Disable "Confirm phone" (Phone confirmation must remain OFF since no OTP is used)
-- 2. Enable Email provider (for Admin Panel login)
-- 3. Create your Admin user in Supabase Auth (Users -> Add User with Email & Password),
--    then update their profile row role to 'admin' and account_status to 'approved':
--    UPDATE public.profiles SET role = 'admin', account_status = 'approved' WHERE email = 'admin@example.com';
-- 4. Run this SQL script in the Supabase SQL Editor.

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. Profiles Table (Driver, Owner, Admin)
CREATE TABLE IF NOT EXISTS public.profiles (
    id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    full_name text NOT NULL,
    phone text UNIQUE,
    email text,
    role text NOT NULL DEFAULT 'driver' CHECK (role IN ('driver', 'owner', 'admin')),
    account_status text NOT NULL DEFAULT 'pending' CHECK (account_status IN ('pending', 'approved', 'blocked')),
    driver_code text DEFAULT 'TR-01',
    is_online boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now()
);

-- 2. Accounting Entries Table (হিসাব)
CREATE TABLE IF NOT EXISTS public.accounting_entries (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id uuid NOT NULL DEFAULT auth.uid() REFERENCES public.profiles(id) ON DELETE CASCADE,
    driver_name text NOT NULL,
    driver_code text DEFAULT 'TR-01',
    owner_name text NOT NULL,
    owner_phone text DEFAULT '',
    land_amount double precision NOT NULL,
    land_unit text NOT NULL CHECK (land_unit IN ('কাঠা', 'বিঘা', 'শতক')),
    bigha_equivalent double precision NOT NULL,
    rate_per_bigha double precision NOT NULL DEFAULT 500,
    total_amount double precision NOT NULL,
    paid_amount double precision NOT NULL DEFAULT 0,
    due_amount double precision NOT NULL DEFAULT 0,
    payment_status text NOT NULL CHECK (payment_status IN ('পরিশোধ', 'বাকি')),
    payment_date text NOT NULL,
    note text DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now()
);

-- 3. Fuel Entries Table (তেলের হিসাব)
CREATE TABLE IF NOT EXISTS public.fuel_entries (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id uuid NOT NULL DEFAULT auth.uid() REFERENCES public.profiles(id) ON DELETE CASCADE,
    driver_name text NOT NULL,
    liters double precision NOT NULL,
    cost_amount double precision NOT NULL DEFAULT 0,
    entry_date text NOT NULL,
    note text DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now()
);

-- 4. Tractor Locations Table (ট্রাক্টরের বর্তমান অবস্থান)
CREATE TABLE IF NOT EXISTS public.tractor_locations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id uuid NOT NULL UNIQUE DEFAULT auth.uid() REFERENCES public.profiles(id) ON DELETE CASCADE,
    driver_name text NOT NULL,
    driver_code text DEFAULT 'TR-01',
    latitude double precision NOT NULL,
    longitude double precision NOT NULL,
    place_label text DEFAULT '',
    is_active boolean NOT NULL DEFAULT true,
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- 5. Auto-create Profile on Auth User Signup
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_role text;
    v_status text;
    v_auto_verify boolean;
BEGIN
    v_role := COALESCE(NEW.raw_user_meta_data->>'role', 'driver');
    IF v_role NOT IN ('driver', 'owner', 'admin') THEN
        v_role := 'driver';
    END IF;

    SELECT COALESCE(
        (SELECT all_verification_enabled FROM public.app_settings WHERE id = 'main'),
        false
    ) INTO v_auto_verify;

    IF v_role = 'admin' OR v_auto_verify THEN
        v_status := 'approved';
    ELSE
        v_status := 'pending';
    END IF;

    INSERT INTO public.profiles (id, full_name, phone, email, role, account_status, driver_code)
    VALUES (
        NEW.id,
        COALESCE(NEW.raw_user_meta_data->>'full_name', 'ব্যবহারকারী'),
        COALESCE(NEW.raw_user_meta_data->>'phone', NEW.phone),
        CASE WHEN NEW.email LIKE 'tb.%@tractorbondhu.com' THEN NULL ELSE NEW.email END,
        v_role,
        v_status,
        COALESCE(NEW.raw_user_meta_data->>'driver_code', 'TR-01')
    )
    ON CONFLICT (id) DO NOTHING;

    IF NEW.email LIKE 'tb.%@tractorbondhu.com' AND NEW.email_confirmed_at IS NULL THEN
        BEGIN
            UPDATE auth.users
            SET email_confirmed_at = now()
            WHERE id = NEW.id;
        EXCEPTION WHEN OTHERS THEN
            NULL;
        END;
    END IF;

    RETURN NEW;
END;
$$;

-- Auto-confirm phone-mapped accounts BEFORE INSERT so signup returns a session immediately
CREATE OR REPLACE FUNCTION public.auto_confirm_phone_mapped_users()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NEW.email LIKE 'tb.%@tractorbondhu.com' THEN
        NEW.email_confirmed_at := COALESCE(NEW.email_confirmed_at, now());
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS before_auth_user_created ON auth.users;
CREATE TRIGGER before_auth_user_created
    BEFORE INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.auto_confirm_phone_mapped_users();

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- Confirm any previously created phone-mapped accounts
UPDATE auth.users
SET email_confirmed_at = COALESCE(email_confirmed_at, now())
WHERE email LIKE 'tb.%@tractorbondhu.com' AND email_confirmed_at IS NULL;

-- Zero-OTP, Zero-Rate-Limit Registration RPC for Driver & Owner (Name + Phone + Password)
CREATE OR REPLACE FUNCTION public.register_tractor_user(
    p_full_name text,
    p_phone text,
    p_internal_email text,
    p_password text,
    p_role text,
    p_driver_code text DEFAULT 'TR-01'
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions, auth
AS $$
DECLARE
    v_user_id uuid;
    v_role text;
    v_auto_verify boolean;
    v_initial_status text;
BEGIN
    v_role := LOWER(TRIM(COALESCE(p_role, 'driver')));
    IF v_role NOT IN ('driver', 'owner') THEN
        RAISE EXCEPTION 'Invalid role';
    END IF;

    IF LENGTH(COALESCE(p_password, '')) < 6 THEN
        RAISE EXCEPTION 'Password should be at least 6 characters';
    END IF;

    IF EXISTS (
        SELECT 1 FROM auth.users
        WHERE email = p_internal_email
    ) OR EXISTS (
        SELECT 1 FROM public.profiles
        WHERE phone = TRIM(p_phone)
    ) THEN
        RAISE EXCEPTION 'USER_ALREADY_EXISTS';
    END IF;

    SELECT COALESCE(
        (SELECT all_verification_enabled FROM public.app_settings WHERE id = 'main'),
        false
    ) INTO v_auto_verify;
    v_initial_status := CASE WHEN v_auto_verify THEN 'approved' ELSE 'pending' END;

    v_user_id := gen_random_uuid();

    INSERT INTO auth.users (
        instance_id,
        id,
        aud,
        role,
        email,
        encrypted_password,
        email_confirmed_at,
        raw_app_meta_data,
        raw_user_meta_data,
        created_at,
        updated_at,
        confirmation_token,
        recovery_token,
        email_change_token_new,
        email_change,
        is_sso_user
    )
    VALUES (
        '00000000-0000-0000-0000-000000000000'::uuid,
        v_user_id,
        'authenticated',
        'authenticated',
        p_internal_email,
        crypt(p_password, gen_salt('bf')),
        now(),
        '{"provider":"email","providers":["email"]}'::jsonb,
        jsonb_build_object(
            'full_name', TRIM(p_full_name),
            'phone', TRIM(p_phone),
            'role', v_role,
            'driver_code', COALESCE(p_driver_code, 'TR-01'),
            'account_status', v_initial_status
        ),
        now(),
        now(),
        '',
        '',
        '',
        '',
        false
    );

    INSERT INTO auth.identities (
        id,
        user_id,
        provider_id,
        identity_data,
        provider,
        last_sign_in_at,
        created_at,
        updated_at
    )
    VALUES (
        gen_random_uuid(),
        v_user_id,
        v_user_id::text,
        jsonb_build_object(
            'sub', v_user_id::text,
            'email', p_internal_email,
            'email_verified', true,
            'phone_verified', false
        ),
        'email',
        now(),
        now(),
        now()
    );

    RETURN v_user_id;
END;
$$;

REVOKE ALL ON FUNCTION public.register_tractor_user(text, text, text, text, text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.register_tractor_user(text, text, text, text, text, text) TO anon, authenticated;

-- 6. Helper functions for RLS
CREATE OR REPLACE FUNCTION public.is_approved_user()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.profiles
        WHERE id = auth.uid() AND account_status = 'approved'
    );
$$;

CREATE OR REPLACE FUNCTION public.is_admin_user()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.profiles
        WHERE id = auth.uid() AND role = 'admin' AND account_status = 'approved'
    );
$$;

GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON public.profiles TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.accounting_entries TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.fuel_entries TO authenticated;
GRANT SELECT, INSERT, UPDATE ON public.tractor_locations TO authenticated;
GRANT EXECUTE ON FUNCTION public.is_approved_user() TO authenticated;
GRANT EXECUTE ON FUNCTION public.is_admin_user() TO authenticated;

-- 7. Row Level Security (RLS)
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.accounting_entries ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fuel_entries ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tractor_locations ENABLE ROW LEVEL SECURITY;

-- Profiles policies
DROP POLICY IF EXISTS "Users can view own profile or admin can view all" ON public.profiles;
CREATE POLICY "Users can view own profile or admin can view all"
    ON public.profiles FOR SELECT
    USING (auth.uid() = id OR public.is_admin_user());

DROP POLICY IF EXISTS "Users can insert own profile" ON public.profiles;
CREATE POLICY "Users can insert own profile"
    ON public.profiles FOR INSERT
    WITH CHECK (auth.uid() = id AND role IN ('driver', 'owner'));

DROP POLICY IF EXISTS "Users can update own profile fields" ON public.profiles;
CREATE POLICY "Users can update own profile fields"
    ON public.profiles FOR UPDATE
    USING (auth.uid() = id OR public.is_admin_user())
    WITH CHECK (
        public.is_admin_user()
        OR (
            auth.uid() = id
            AND role = (SELECT p.role FROM public.profiles p WHERE p.id = auth.uid())
            AND account_status = (SELECT p.account_status FROM public.profiles p WHERE p.id = auth.uid())
        )
    );

-- Accounting policies (strictly isolated per authenticated user)
ALTER TABLE public.accounting_entries
    ALTER COLUMN driver_id SET DEFAULT auth.uid();

DROP POLICY IF EXISTS "Approved users can view accounting entries" ON public.accounting_entries;
CREATE POLICY "Approved users can view accounting entries"
    ON public.accounting_entries FOR SELECT
    USING (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can insert accounting entries" ON public.accounting_entries;
CREATE POLICY "Approved users can insert accounting entries"
    ON public.accounting_entries FOR INSERT
    WITH CHECK (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can update accounting entries" ON public.accounting_entries;
CREATE POLICY "Approved users can update accounting entries"
    ON public.accounting_entries FOR UPDATE
    USING (public.is_approved_user() AND driver_id = auth.uid())
    WITH CHECK (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can delete accounting entries" ON public.accounting_entries;
CREATE POLICY "Approved users can delete accounting entries"
    ON public.accounting_entries FOR DELETE
    USING (public.is_approved_user() AND driver_id = auth.uid());

-- Fuel policies (strictly isolated per authenticated user)
ALTER TABLE public.fuel_entries
    ALTER COLUMN driver_id SET DEFAULT auth.uid();

DROP POLICY IF EXISTS "Approved users can view fuel entries" ON public.fuel_entries;
CREATE POLICY "Approved users can view fuel entries"
    ON public.fuel_entries FOR SELECT
    USING (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can insert fuel entries" ON public.fuel_entries;
CREATE POLICY "Approved users can insert fuel entries"
    ON public.fuel_entries FOR INSERT
    WITH CHECK (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can update fuel entries" ON public.fuel_entries;
CREATE POLICY "Approved users can update fuel entries"
    ON public.fuel_entries FOR UPDATE
    USING (public.is_approved_user() AND driver_id = auth.uid())
    WITH CHECK (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can delete fuel entries" ON public.fuel_entries;
CREATE POLICY "Approved users can delete fuel entries"
    ON public.fuel_entries FOR DELETE
    USING (public.is_approved_user() AND driver_id = auth.uid());

-- Tractor locations policies (strictly isolated per authenticated user)
ALTER TABLE public.tractor_locations
    ALTER COLUMN driver_id SET DEFAULT auth.uid();

DROP POLICY IF EXISTS "Approved users can view tractor locations" ON public.tractor_locations;
CREATE POLICY "Approved users can view tractor locations"
    ON public.tractor_locations FOR SELECT
    USING (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can upsert tractor locations" ON public.tractor_locations;
CREATE POLICY "Approved users can upsert tractor locations"
    ON public.tractor_locations FOR INSERT
    WITH CHECK (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can update tractor locations" ON public.tractor_locations;
CREATE POLICY "Approved users can update tractor locations"
    ON public.tractor_locations FOR UPDATE
    USING (public.is_approved_user() AND driver_id = auth.uid())
    WITH CHECK (public.is_approved_user() AND driver_id = auth.uid());

-- =========================================================
-- 8. ADMIN LOGIN EMAIL & PASSWORD SETUP (SQL Editor Only)
-- =========================================================
-- This function can ONLY be executed from the Supabase SQL Editor (postgres role).
-- It is NOT accessible from the mobile app.
CREATE OR REPLACE FUNCTION public.setup_admin_account(
    p_email text,
    p_password text,
    p_full_name text DEFAULT 'অ্যাডমিন'
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions, auth
AS $$
DECLARE
    v_user_id uuid;
    v_email text;
BEGIN
    v_email := LOWER(TRIM(p_email));
    IF v_email = '' OR POSITION('@' IN v_email) = 0 THEN
        RAISE EXCEPTION 'Valid admin email is required';
    END IF;
    IF LENGTH(COALESCE(p_password, '')) < 6 THEN
        RAISE EXCEPTION 'Admin password must be at least 6 characters';
    END IF;

    SELECT id INTO v_user_id FROM auth.users WHERE LOWER(email) = v_email LIMIT 1;

    IF v_user_id IS NULL THEN
        v_user_id := gen_random_uuid();

        INSERT INTO auth.users (
            instance_id,
            id,
            aud,
            role,
            email,
            encrypted_password,
            email_confirmed_at,
            raw_app_meta_data,
            raw_user_meta_data,
            created_at,
            updated_at,
            confirmation_token,
            recovery_token,
            email_change_token_new,
            email_change,
            is_sso_user
        )
        VALUES (
            '00000000-0000-0000-0000-000000000000'::uuid,
            v_user_id,
            'authenticated',
            'authenticated',
            v_email,
            crypt(p_password, gen_salt('bf')),
            now(),
            '{"provider":"email","providers":["email"]}'::jsonb,
            jsonb_build_object(
                'full_name', TRIM(p_full_name),
                'role', 'admin',
                'account_status', 'approved'
            ),
            now(),
            now(),
            '',
            '',
            '',
            '',
            false
        );

        INSERT INTO auth.identities (
            id,
            user_id,
            provider_id,
            identity_data,
            provider,
            last_sign_in_at,
            created_at,
            updated_at
        )
        VALUES (
            gen_random_uuid(),
            v_user_id,
            v_user_id::text,
            jsonb_build_object(
                'sub', v_user_id::text,
                'email', v_email,
                'email_verified', true,
                'phone_verified', false
            ),
            'email',
            now(),
            now(),
            now()
        );
    ELSE
        UPDATE auth.users
        SET
            encrypted_password = crypt(p_password, gen_salt('bf')),
            email_confirmed_at = COALESCE(email_confirmed_at, now()),
            raw_user_meta_data = COALESCE(raw_user_meta_data, '{}'::jsonb) || jsonb_build_object(
                'full_name', TRIM(p_full_name),
                'role', 'admin',
                'account_status', 'approved'
            ),
            updated_at = now()
        WHERE id = v_user_id;
    END IF;

    INSERT INTO public.profiles (id, full_name, email, role, account_status)
    VALUES (v_user_id, TRIM(p_full_name), v_email, 'admin', 'approved')
    ON CONFLICT (id) DO UPDATE SET
        full_name = EXCLUDED.full_name,
        email = EXCLUDED.email,
        role = 'admin',
        account_status = 'approved';

    RETURN v_user_id;
END;
$$;

REVOKE ALL ON FUNCTION public.setup_admin_account(text, text, text) FROM PUBLIC, anon, authenticated;

-- Allow an already-logged-in approved Admin to update their own Email & Password from the Admin Panel
CREATE OR REPLACE FUNCTION public.update_my_admin_credentials(
    p_new_email text DEFAULT NULL,
    p_new_password text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions, auth
AS $$
DECLARE
    v_admin_id uuid;
    v_email text;
    v_password text;
BEGIN
    IF NOT public.is_admin_user() THEN
        RAISE EXCEPTION 'Only an approved admin can update admin credentials';
    END IF;

    v_admin_id := auth.uid();
    v_email := NULLIF(LOWER(TRIM(COALESCE(p_new_email, ''))), '');
    v_password := NULLIF(COALESCE(p_new_password, ''), '');

    IF v_email IS NULL AND v_password IS NULL THEN
        RAISE EXCEPTION 'Provide a new email or password';
    END IF;

    IF v_email IS NOT NULL THEN
        IF POSITION('@' IN v_email) = 0 THEN
            RAISE EXCEPTION 'Invalid email format';
        END IF;
        IF EXISTS (SELECT 1 FROM auth.users WHERE LOWER(email) = v_email AND id <> v_admin_id) THEN
            RAISE EXCEPTION 'USER_ALREADY_EXISTS';
        END IF;

        UPDATE auth.users
        SET
            email = v_email,
            email_confirmed_at = now(),
            updated_at = now()
        WHERE id = v_admin_id;

        UPDATE auth.identities
        SET
            identity_data = COALESCE(identity_data, '{}'::jsonb) || jsonb_build_object('email', v_email),
            updated_at = now()
        WHERE user_id = v_admin_id AND provider = 'email';

        UPDATE public.profiles
        SET email = v_email
        WHERE id = v_admin_id;
    END IF;

    IF v_password IS NOT NULL THEN
        IF LENGTH(v_password) < 6 THEN
            RAISE EXCEPTION 'Password should be at least 6 characters';
        END IF;
        UPDATE auth.users
        SET
            encrypted_password = crypt(v_password, gen_salt('bf')),
            updated_at = now()
        WHERE id = v_admin_id;
    END IF;
END;
$$;

REVOKE ALL ON FUNCTION public.update_my_admin_credentials(text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.update_my_admin_credentials(text, text) TO authenticated;

-- Check if an admin account already exists (returns true/false without exposing credentials)
CREATE OR REPLACE FUNCTION public.has_admin_account()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1 FROM public.profiles
        WHERE role = 'admin'
    );
$$;

REVOKE ALL ON FUNCTION public.has_admin_account() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.has_admin_account() TO anon, authenticated;

-- One-time-only First-Time Admin Setup from the app (automatically locked once 1 admin exists)
CREATE OR REPLACE FUNCTION public.setup_initial_admin(
    p_email text,
    p_password text,
    p_full_name text DEFAULT 'অ্যাডমিন'
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions, auth
AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM public.profiles WHERE role = 'admin') THEN
        RAISE EXCEPTION 'ADMIN_ALREADY_EXISTS';
    END IF;

    RETURN public.setup_admin_account(p_email, p_password, p_full_name);
END;
$$;

REVOKE ALL ON FUNCTION public.setup_initial_admin(text, text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.setup_initial_admin(text, text, text) TO anon, authenticated;

-- To set or change your Admin login Email and Password manually, run this in Supabase SQL Editor:
-- SELECT public.setup_admin_account('your-admin@email.com', 'YourStrongPassword123', 'অ্যাডমিন');

-- =========================================================
-- 9. DRIVER APP UPDATES: SHOTOK, TIME, LAND MEASUREMENT & DEVELOPER PROFILE
-- =========================================================

-- Add exact time & shotok tracking columns cleanly to existing tables
ALTER TABLE public.accounting_entries
    ADD COLUMN IF NOT EXISTS land_shotok double precision DEFAULT 0,
    ADD COLUMN IF NOT EXISTS entry_time text DEFAULT '',
    ADD COLUMN IF NOT EXISTS owner_phone text DEFAULT '';

ALTER TABLE public.fuel_entries
    ADD COLUMN IF NOT EXISTS entry_time text DEFAULT '';

-- Backfill land_shotok for existing rows if needed
UPDATE public.accounting_entries
SET land_shotok = CASE
    WHEN land_unit = 'শতক' THEN land_amount
    ELSE ROUND((bigha_equivalent * 33.0)::numeric, 2)::double precision
END
WHERE land_shotok IS NULL OR land_shotok = 0;

-- Performance indexes for daily history, user isolation, and real-time sorting
CREATE INDEX IF NOT EXISTS idx_accounting_driver_id ON public.accounting_entries (driver_id);
CREATE INDEX IF NOT EXISTS idx_accounting_payment_date ON public.accounting_entries (payment_date);
CREATE INDEX IF NOT EXISTS idx_accounting_created_at ON public.accounting_entries (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_fuel_driver_id ON public.fuel_entries (driver_id);
CREATE INDEX IF NOT EXISTS idx_fuel_entry_date ON public.fuel_entries (entry_date);
CREATE INDEX IF NOT EXISTS idx_fuel_created_at ON public.fuel_entries (created_at DESC);

-- 10. GPS Land Measurements Table (জমি পরিমাপ)
CREATE TABLE IF NOT EXISTS public.land_measurements (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id uuid NOT NULL DEFAULT auth.uid() REFERENCES public.profiles(id) ON DELETE CASCADE,
    driver_name text NOT NULL,
    driver_code text DEFAULT 'TR-01',
    land_shotok double precision NOT NULL,
    area_sq_meters double precision NOT NULL,
    perimeter_meters double precision NOT NULL DEFAULT 0,
    point_count integer NOT NULL DEFAULT 0,
    boundary_points jsonb NOT NULL DEFAULT '[]'::jsonb,
    started_at text NOT NULL,
    ended_at text NOT NULL,
    measured_date text NOT NULL,
    note text DEFAULT '',
    created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.land_measurements
    ALTER COLUMN driver_id SET DEFAULT auth.uid();

CREATE INDEX IF NOT EXISTS idx_land_measurements_driver_id ON public.land_measurements (driver_id);
CREATE INDEX IF NOT EXISTS idx_land_measurements_date ON public.land_measurements (measured_date);
CREATE INDEX IF NOT EXISTS idx_land_measurements_created_at ON public.land_measurements (created_at DESC);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.land_measurements TO authenticated;
ALTER TABLE public.land_measurements ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Approved users can view land measurements" ON public.land_measurements;
CREATE POLICY "Approved users can view land measurements"
    ON public.land_measurements FOR SELECT
    USING (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can insert land measurements" ON public.land_measurements;
CREATE POLICY "Approved users can insert land measurements"
    ON public.land_measurements FOR INSERT
    WITH CHECK (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can update land measurements" ON public.land_measurements;
CREATE POLICY "Approved users can update land measurements"
    ON public.land_measurements FOR UPDATE
    USING (public.is_approved_user() AND driver_id = auth.uid())
    WITH CHECK (public.is_approved_user() AND driver_id = auth.uid());

DROP POLICY IF EXISTS "Approved users can delete land measurements" ON public.land_measurements;
CREATE POLICY "Approved users can delete land measurements"
    ON public.land_measurements FOR DELETE
    USING (public.is_approved_user() AND driver_id = auth.uid());

-- 11. Developer Profile Table (Synchronized across Driver, Owner, and Admin apps)
CREATE TABLE IF NOT EXISTS public.developer_profile (
    id text PRIMARY KEY DEFAULT 'main',
    full_name text NOT NULL DEFAULT 'Sourov Khan',
    age integer NOT NULL DEFAULT 24,
    location text NOT NULL DEFAULT 'Thakurgaon, Bangladesh',
    photo_url text,
    updated_at timestamptz NOT NULL DEFAULT now()
);

INSERT INTO public.developer_profile (id, full_name, age, location)
VALUES ('main', 'Sourov Khan', 24, 'Thakurgaon, Bangladesh')
ON CONFLICT (id) DO UPDATE SET full_name = 'Sourov Khan';

GRANT SELECT ON public.developer_profile TO anon, authenticated;
GRANT INSERT, UPDATE ON public.developer_profile TO authenticated;

ALTER TABLE public.developer_profile ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Anyone can view developer profile" ON public.developer_profile;
CREATE POLICY "Anyone can view developer profile"
    ON public.developer_profile FOR SELECT
    USING (true);

DROP POLICY IF EXISTS "Only approved admins can insert developer profile" ON public.developer_profile;
CREATE POLICY "Only approved admins can insert developer profile"
    ON public.developer_profile FOR INSERT
    WITH CHECK (public.is_admin_user());

DROP POLICY IF EXISTS "Only approved admins can update developer profile" ON public.developer_profile;
CREATE POLICY "Only approved admins can update developer profile"
    ON public.developer_profile FOR UPDATE
    USING (public.is_admin_user())
    WITH CHECK (public.is_admin_user());

-- 12. Supabase Storage Bucket for Developer Photo
INSERT INTO storage.buckets (id, name, public)
VALUES ('developer-assets', 'developer-assets', true)
ON CONFLICT (id) DO UPDATE SET public = true;

DROP POLICY IF EXISTS "Public can view developer assets" ON storage.objects;
CREATE POLICY "Public can view developer assets"
    ON storage.objects FOR SELECT
    USING (bucket_id = 'developer-assets');

DROP POLICY IF EXISTS "Approved admins can upload developer assets" ON storage.objects;
CREATE POLICY "Approved admins can upload developer assets"
    ON storage.objects FOR INSERT
    WITH CHECK (bucket_id = 'developer-assets' AND public.is_admin_user());

DROP POLICY IF EXISTS "Approved admins can update developer assets" ON storage.objects;
CREATE POLICY "Approved admins can update developer assets"
    ON storage.objects FOR UPDATE
    USING (bucket_id = 'developer-assets' AND public.is_admin_user())
    WITH CHECK (bucket_id = 'developer-assets' AND public.is_admin_user());

DROP POLICY IF EXISTS "Approved admins can delete developer assets" ON storage.objects;
CREATE POLICY "Approved admins can delete developer assets"
    ON storage.objects FOR DELETE
    USING (bucket_id = 'developer-assets' AND public.is_admin_user());

-- =========================================================
-- 13. BIGHA & KATHA MIGRATION + ALL VERIFICATION SETTINGS
-- =========================================================

ALTER TABLE public.accounting_entries
    DROP CONSTRAINT IF EXISTS accounting_entries_land_unit_check;

ALTER TABLE public.accounting_entries
    ADD CONSTRAINT accounting_entries_land_unit_check
    CHECK (land_unit IN ('কাঠা', 'বিঘা', 'শতক'));

CREATE TABLE IF NOT EXISTS public.app_settings (
    id text PRIMARY KEY DEFAULT 'main',
    all_verification_enabled boolean NOT NULL DEFAULT false,
    updated_at timestamptz NOT NULL DEFAULT now()
);

INSERT INTO public.app_settings (id, all_verification_enabled)
VALUES ('main', false)
ON CONFLICT (id) DO NOTHING;

GRANT SELECT ON public.app_settings TO anon, authenticated;
GRANT INSERT, UPDATE ON public.app_settings TO authenticated;

ALTER TABLE public.app_settings ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Anyone can view app settings" ON public.app_settings;
CREATE POLICY "Anyone can view app settings"
    ON public.app_settings FOR SELECT
    USING (true);

DROP POLICY IF EXISTS "Only approved admins can insert app settings" ON public.app_settings;
CREATE POLICY "Only approved admins can insert app settings"
    ON public.app_settings FOR INSERT
    WITH CHECK (public.is_admin_user());

DROP POLICY IF EXISTS "Only approved admins can update app settings" ON public.app_settings;
CREATE POLICY "Only approved admins can update app settings"
    ON public.app_settings FOR UPDATE
    USING (public.is_admin_user())
    WITH CHECK (public.is_admin_user());

-- =========================================================
-- 14. AUTOMATIC ONE-YEAR USER SUBSCRIPTIONS & RENEWAL SYSTEM
-- =========================================================

CREATE TABLE IF NOT EXISTS public.user_subscriptions (
    user_id uuid PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
    package_name text NOT NULL DEFAULT 'বার্ষিক প্যাকেজ (১ বছর)',
    package_duration_days integer NOT NULL DEFAULT 365,
    start_date timestamptz NOT NULL DEFAULT now(),
    expiry_date timestamptz NOT NULL DEFAULT (now() + interval '1 year'),
    status text NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'expiring_soon', 'expired')),
    renewal_date timestamptz,
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_user_subscriptions_expiry ON public.user_subscriptions (expiry_date);
CREATE INDEX IF NOT EXISTS idx_user_subscriptions_status ON public.user_subscriptions (status);

CREATE OR REPLACE FUNCTION public.compute_subscription_status(p_expiry_date timestamptz)
RETURNS text
LANGUAGE sql
STABLE
AS $$
    SELECT CASE
        WHEN now() >= p_expiry_date THEN 'expired'
        WHEN p_expiry_date <= (now() + interval '30 days') THEN 'expiring_soon'
        ELSE 'active'
    END;
$$;

CREATE OR REPLACE FUNCTION public.create_default_subscription_for_profile()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_start timestamptz;
    v_expiry timestamptz;
BEGIN
    IF NEW.role IN ('driver', 'owner') THEN
        v_start := COALESCE(NEW.created_at, now());
        v_expiry := v_start + interval '1 year';

        INSERT INTO public.user_subscriptions (
            user_id,
            package_name,
            package_duration_days,
            start_date,
            expiry_date,
            status,
            renewal_date,
            updated_at
        )
        VALUES (
            NEW.id,
            'বার্ষিক প্যাকেজ (১ বছর)',
            365,
            v_start,
            v_expiry,
            public.compute_subscription_status(v_expiry),
            NULL,
            now()
        )
        ON CONFLICT (user_id) DO NOTHING;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_profile_created_create_subscription ON public.profiles;
CREATE TRIGGER on_profile_created_create_subscription
    AFTER INSERT ON public.profiles
    FOR EACH ROW EXECUTE FUNCTION public.create_default_subscription_for_profile();

-- Backfill real 1-year subscriptions for all existing driver/owner accounts
INSERT INTO public.user_subscriptions (
    user_id,
    package_name,
    package_duration_days,
    start_date,
    expiry_date,
    status,
    renewal_date,
    updated_at
)
SELECT
    p.id,
    'বার্ষিক প্যাকেজ (১ বছর)',
    365,
    p.created_at,
    p.created_at + interval '1 year',
    public.compute_subscription_status(p.created_at + interval '1 year'),
    NULL,
    now()
FROM public.profiles p
WHERE p.role IN ('driver', 'owner')
ON CONFLICT (user_id) DO NOTHING;

-- When a pending driver is approved (activated after ৳1,000 recharge), start their real 1-year validity from the approval timestamp
CREATE OR REPLACE FUNCTION public.activate_subscription_on_approval()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_now timestamptz := now();
BEGIN
    IF OLD.account_status = 'pending' AND NEW.account_status = 'approved' AND NEW.role IN ('driver', 'owner') THEN
        INSERT INTO public.user_subscriptions (
            user_id,
            package_name,
            package_duration_days,
            start_date,
            expiry_date,
            status,
            renewal_date,
            updated_at
        )
        VALUES (
            NEW.id,
            'বার্ষিক প্যাকেজ (১ বছর)',
            365,
            v_now,
            v_now + interval '1 year',
            'active',
            NULL,
            v_now
        )
        ON CONFLICT (user_id) DO UPDATE SET
            start_date = CASE WHEN public.user_subscriptions.renewal_date IS NULL THEN v_now ELSE public.user_subscriptions.start_date END,
            expiry_date = CASE WHEN public.user_subscriptions.renewal_date IS NULL THEN (v_now + interval '1 year') ELSE public.user_subscriptions.expiry_date END,
            status = CASE WHEN public.user_subscriptions.renewal_date IS NULL THEN 'active' ELSE public.compute_subscription_status(public.user_subscriptions.expiry_date) END,
            updated_at = v_now;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_profile_approved_activate_subscription ON public.profiles;
CREATE TRIGGER on_profile_approved_activate_subscription
    AFTER UPDATE OF account_status ON public.profiles
    FOR EACH ROW EXECUTE FUNCTION public.activate_subscription_on_approval();

-- Keep DB-level RLS enforcement aware of subscription expiry while still allowing users to read their own profile/subscription
CREATE OR REPLACE FUNCTION public.is_approved_user()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.profiles p
        LEFT JOIN public.user_subscriptions s ON s.user_id = p.id
        WHERE p.id = auth.uid()
          AND p.account_status = 'approved'
          AND (
              p.role = 'admin'
              OR s.expiry_date IS NULL
              OR now() < s.expiry_date
          )
    );
$$;

GRANT SELECT, INSERT, UPDATE ON public.user_subscriptions TO authenticated;
ALTER TABLE public.user_subscriptions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users view own subscription or admin views all" ON public.user_subscriptions;
CREATE POLICY "Users view own subscription or admin views all"
    ON public.user_subscriptions FOR SELECT
    USING (auth.uid() = user_id OR public.is_admin_user());

DROP POLICY IF EXISTS "Only approved admins can insert subscriptions" ON public.user_subscriptions;
CREATE POLICY "Only approved admins can insert subscriptions"
    ON public.user_subscriptions FOR INSERT
    WITH CHECK (public.is_admin_user());

DROP POLICY IF EXISTS "Only approved admins can update subscriptions" ON public.user_subscriptions;
CREATE POLICY "Only approved admins can update subscriptions"
    ON public.user_subscriptions FOR UPDATE
    USING (public.is_admin_user())
    WITH CHECK (public.is_admin_user());

-- Admin RPC: Renew a user's 1-year subscription using exact renewal date logic
-- - If expired: starts from now() and expires at now() + 1 year
-- - If active: preserves remaining paid days and extends existing expiry_date + 1 year
CREATE OR REPLACE FUNCTION public.renew_user_subscription(p_user_id uuid)
RETURNS SETOF public.user_subscriptions
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_now timestamptz := now();
    v_existing_expiry timestamptz;
    v_profile_created timestamptz;
    v_new_start timestamptz;
    v_new_expiry timestamptz;
BEGIN
    IF NOT public.is_admin_user() THEN
        RAISE EXCEPTION 'Only an approved admin can renew subscriptions';
    END IF;

    SELECT created_at INTO v_profile_created
    FROM public.profiles
    WHERE id = p_user_id;

    IF v_profile_created IS NULL THEN
        RAISE EXCEPTION 'User profile not found';
    END IF;

    SELECT expiry_date INTO v_existing_expiry
    FROM public.user_subscriptions
    WHERE user_id = p_user_id;

    IF v_existing_expiry IS NULL THEN
        v_existing_expiry := v_profile_created + interval '1 year';
    END IF;

    IF v_now >= v_existing_expiry THEN
        -- Already expired: fresh 1-year period starting today
        v_new_start := v_now;
        v_new_expiry := v_now + interval '1 year';
    ELSE
        -- Early renewal: reset cycle start to today and add 1 year to existing expiry so remaining paid time is preserved
        v_new_start := v_now;
        v_new_expiry := v_existing_expiry + interval '1 year';
    END IF;

    INSERT INTO public.user_subscriptions (
        user_id,
        package_name,
        package_duration_days,
        start_date,
        expiry_date,
        status,
        renewal_date,
        updated_at
    )
    VALUES (
        p_user_id,
        'বার্ষিক প্যাকেজ (১ বছর)',
        365,
        v_new_start,
        v_new_expiry,
        public.compute_subscription_status(v_new_expiry),
        v_now,
        v_now
    )
    ON CONFLICT (user_id) DO UPDATE SET
        package_name = 'বার্ষিক প্যাকেজ (১ বছর)',
        package_duration_days = 365,
        start_date = EXCLUDED.start_date,
        expiry_date = EXCLUDED.expiry_date,
        status = EXCLUDED.status,
        renewal_date = EXCLUDED.renewal_date,
        updated_at = EXCLUDED.updated_at;

    UPDATE public.profiles
    SET account_status = 'approved'
    WHERE id = p_user_id AND account_status = 'pending';

    RETURN QUERY
    SELECT * FROM public.user_subscriptions WHERE user_id = p_user_id;
END;
$$;

REVOKE ALL ON FUNCTION public.renew_user_subscription(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.renew_user_subscription(uuid) TO authenticated;

-- Admin RPC: Synchronize stored subscription statuses against real server time
CREATE OR REPLACE FUNCTION public.sync_expired_subscriptions()
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_updated integer;
BEGIN
    IF NOT public.is_admin_user() THEN
        RAISE EXCEPTION 'Only an approved admin can sync subscriptions';
    END IF;

    UPDATE public.user_subscriptions
    SET
        status = public.compute_subscription_status(expiry_date),
        updated_at = now()
    WHERE status IS DISTINCT FROM public.compute_subscription_status(expiry_date);

    GET DIAGNOSTICS v_updated = ROW_COUNT;
    RETURN v_updated;
END;
$$;

REVOKE ALL ON FUNCTION public.sync_expired_subscriptions() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.sync_expired_subscriptions() TO authenticated;



