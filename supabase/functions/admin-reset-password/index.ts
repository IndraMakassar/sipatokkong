// =====================================================================
// admin-reset-password — allows an active foundation admin to reset
// another user's password without shipping `service_role` in the APK.
//
// Security gates:
//  1. Caller must present a valid Supabase Auth user JWT (`Authorization: Bearer ...`).
//  2. Caller's row in `public.profiles` must have `role = 'admin'` and `is_active = true`.
//  3. Target user must exist in `public.profiles` (and cannot be another admin unless self).
//  4. New password must be at least 6 characters.
// =====================================================================

import { createClient } from 'jsr:@supabase/supabase-js@2'

const MIN_PASSWORD_LENGTH = 6

interface ResetPayload {
  user_id?: string
  new_password?: string
}

Deno.serve(async (req: Request) => {
  if (req.method !== 'POST') {
    return Response.json({ error: 'Method not allowed' }, { status: 405 })
  }

  const authHeader = req.headers.get('Authorization') ?? ''
  const jwt = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : ''
  if (!jwt) {
    return Response.json({ error: 'Sesi tidak ditemukan. Silakan login ulang.' }, { status: 401 })
  }

  try {
    const supabaseUrl = Deno.env.get('SUPABASE_URL')
    const serviceRoleKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')
    if (!supabaseUrl || !serviceRoleKey) {
      throw new Error('Server configuration incomplete')
    }

    const admin = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    })

    // 1. Verify caller identity from JWT
    const { data: userData, error: userError } = await admin.auth.getUser(jwt)
    if (userError || !userData?.user) {
      return Response.json({ error: 'Sesi tidak valid atau sudah kedaluwarsa.' }, { status: 401 })
    }
    const callerId = userData.user.id

    // 2. Verify caller is an active admin in public.profiles
    const { data: callerProfile, error: callerProfileErr } = await admin
      .from('profiles')
      .select('role, is_active')
      .eq('id', callerId)
      .maybeSingle()

    if (callerProfileErr || !callerProfile || callerProfile.role !== 'admin' || !callerProfile.is_active) {
      return Response.json({ error: 'Hanya admin aktif yang dapat mereset password.' }, { status: 403 })
    }

    // 3. Validate request body
    const body = (await req.json()) as ResetPayload
    const targetUserId = (body.user_id ?? '').trim()
    const newPassword = body.new_password ?? ''

    if (!targetUserId) {
      return Response.json({ error: 'ID pengguna wajib diisi.' }, { status: 400 })
    }
    if (newPassword.length < MIN_PASSWORD_LENGTH) {
      return Response.json(
        { error: `Password baru minimal ${MIN_PASSWORD_LENGTH} karakter.` },
        { status: 400 },
      )
    }

    const { data: targetProfile, error: targetErr } = await admin
      .from('profiles')
      .select('id, role')
      .eq('id', targetUserId)
      .maybeSingle()

    if (targetErr || !targetProfile) {
      return Response.json({ error: 'Akun pengguna tidak ditemukan.' }, { status: 404 })
    }
    if (targetProfile.role === 'admin' && targetProfile.id !== callerId) {
      return Response.json({ error: 'Tidak dapat mereset password sesama admin.' }, { status: 403 })
    }

    // 4. Perform password update via Admin Auth API
    const { error: updateErr } = await admin.auth.admin.updateUserById(targetUserId, {
      password: newPassword,
    })
    if (updateErr) {
      return Response.json({ error: `Gagal memperbarui password: ${updateErr.message}` }, { status: 400 })
    }

    return Response.json({ ok: true })
  } catch (e) {
    console.error(`admin-reset-password: ${(e as Error).message}`)
    return Response.json({ error: 'Terjadi kesalahan pada server.' }, { status: 500 })
  }
})
