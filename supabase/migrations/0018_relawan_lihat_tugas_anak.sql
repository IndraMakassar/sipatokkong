-- =====================================================================
-- Sipatokkong — 0018: allow volunteers to see all tasks on assigned children
--
-- Previously `tugas_select` admitted `relawan_id = auth.uid()` only, so when
-- two volunteers shared an assigned child neither could see what homework the
-- other had already given. Similarly `can_view_profile` lacked a co-volunteer
-- clause, preventing the UI from resolving the author's name ("Oleh: ...").
--
-- Write / update permissions (`tugas_update`, `edit_program`, `cancel_one_off`)
-- deliberately remain restricted to the original task author (`relawan_id = auth.uid()`).
-- =====================================================================

create or replace function public.can_view_profile(target uuid)
returns boolean
language sql stable security definer set search_path = ''
as $$
    select
        target = auth.uid()
        or public.is_admin()
        -- I am a parent; target is a volunteer assigned to my child
        or exists (
            select 1 from public.anak a
            join public.anak_relawan ar on ar.anak_id = a.id
            where a.orangtua_id = auth.uid() and ar.relawan_id = target
        )
        -- I am a volunteer; target is the parent of a child assigned to me
        or exists (
            select 1 from public.anak_relawan ar
            join public.anak a on a.id = ar.anak_id
            where ar.relawan_id = auth.uid() and a.orangtua_id = target
        )
        -- I am a volunteer; target is a co-volunteer assigned to the same child
        or exists (
            select 1 from public.anak_relawan me
            join public.anak_relawan peer on peer.anak_id = me.anak_id
            where me.relawan_id = auth.uid() and peer.relawan_id = target
        )
$$;

drop policy if exists tugas_select on public.tugas;
create policy tugas_select on public.tugas
    for select to authenticated
    using (
        public.is_admin()
        or relawan_id = auth.uid()
        or public.is_relawan_of(anak_id)
        or public.is_parent_of(anak_id)
    );
