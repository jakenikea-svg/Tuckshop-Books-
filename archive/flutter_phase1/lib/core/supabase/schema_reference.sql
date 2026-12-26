-- =============================================================================
-- Tuckshop Books — Supabase PostgreSQL Schema & Row Level Security (Phases 7, 10, 13)
-- =============================================================================
-- IMPORTANT:
-- * Run inside your Supabase SQL Editor or via Supabase CLI migrations.
-- * NEVER ship the Supabase `service_role` key inside Android or browser code.
-- * All monetary values are BIGINT minor units (cents / ZiG minor units).
-- * USD and ZiG are strictly separated at the row level.
-- * Financial tables (`sales`, `payments`, `debt_payments`, `audit_logs`) are
--   append-only: UPDATE/DELETE are blocked by RLS and triggers where appropriate.
-- =============================================================================

create extension if not exists "pgcrypto";

-- Helper: returns true if the authenticated user belongs to a shop (active member or owner)
create or replace function public.is_shop_member(target_shop_id uuid)
returns boolean
language sql
stable
security definer
as $$
  select exists (
    select 1 from public.shops s
    where s.id = target_shop_id and s.owner_id = auth.uid()
  ) or exists (
    select 1 from public.branch_members m
    where m.shop_id = target_shop_id
      and m.user_id = auth.uid()
      and m.is_active = true
  );
$$;

-- Helper: checks role permission inside a shop (principle of least privilege)
create or replace function public.has_shop_role(target_shop_id uuid, allowed_roles text[])
returns boolean
language sql
stable
security definer
as $$
  select exists (
    select 1 from public.shops s
    where s.id = target_shop_id and s.owner_id = auth.uid()
  ) or exists (
    select 1 from public.branch_members m
    where m.shop_id = target_shop_id
      and m.user_id = auth.uid()
      and m.is_active = true
      and m.role = any(allowed_roles)
  );
$$;

-- -----------------------------------------------------------------------------
-- Core Tables
-- -----------------------------------------------------------------------------
create table if not exists public.shops (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id),
  name text not null,
  phone text not null,
  address text,
  timezone text not null default 'Africa/Harare',
  default_currency text not null default 'USD' check (default_currency in ('USD', 'ZIG')),
  is_active boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.branches (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  name text not null,
  location text not null,
  contact_phone text,
  manager_user_id uuid references auth.users(id),
  is_active boolean not null default true,
  opened_at timestamptz not null default now()
);

create table if not exists public.branch_members (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  branch_id uuid references public.branches(id),
  user_id uuid not null references auth.users(id),
  full_name text not null,
  phone text not null,
  role text not null check (role in ('OWNER','ADMIN','BRANCH_MANAGER','CASHIER','STOCK_CONTROLLER')),
  custom_permissions jsonb not null default '{}'::jsonb,
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  unique (shop_id, user_id)
);

create table if not exists public.products (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  branch_id uuid references public.branches(id),
  name text not null,
  category text not null,
  unit text not null,
  currency text not null check (currency in ('USD', 'ZIG')),
  cost_price bigint not null check (cost_price >= 0),
  selling_price bigint not null check (selling_price >= 0),
  quantity integer not null default 0,
  low_stock_level integer not null default 5,
  is_active boolean not null default true,
  version integer not null default 1
);

create table if not exists public.customers (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  name text not null,
  phone text not null,
  notes text,
  is_active boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.sales (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  branch_id uuid references public.branches(id),
  cashier_user_id uuid references auth.users(id),
  sale_number text not null,
  idempotency_key text unique,
  sale_mode text not null check (sale_mode in ('INDIVIDUAL', 'COUNT')),
  customer_id uuid references public.customers(id),
  currency text not null check (currency in ('USD', 'ZIG')),
  subtotal bigint not null check (subtotal >= 0),
  discount bigint not null default 0 check (discount >= 0),
  total bigint not null check (total >= 0),
  status text not null default 'COMPLETED' check (status in ('COMPLETED','VOIDED','REVERSED')),
  void_reason text,
  is_estimate boolean not null default false,
  created_at timestamptz not null default now()
);

create table if not exists public.sale_items (
  id uuid primary key default gen_random_uuid(),
  sale_id uuid not null references public.sales(id),
  product_id uuid not null references public.products(id),
  product_name text not null,
  quantity integer not null check (quantity > 0),
  cost_price bigint not null,
  selling_price bigint not null,
  line_total bigint not null
);

create table if not exists public.payments (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  sale_id uuid not null references public.sales(id),
  amount bigint not null check (amount > 0),
  currency text not null check (currency in ('USD', 'ZIG')),
  payment_method text not null check (payment_method in ('CASH', 'MOBILE_MONEY')),
  created_at timestamptz not null default now()
);

create table if not exists public.debt_payments (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  customer_id uuid not null references public.customers(id),
  sale_id uuid references public.sales(id),
  amount bigint not null check (amount > 0),
  currency text not null check (currency in ('USD', 'ZIG')),
  payment_method text not null check (payment_method in ('CASH', 'MOBILE_MONEY')),
  note text,
  created_at timestamptz not null default now()
);

create table if not exists public.expenses (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  branch_id uuid references public.branches(id),
  category text not null,
  description text not null,
  amount bigint not null check (amount > 0),
  currency text not null check (currency in ('USD', 'ZIG')),
  payment_method text not null check (payment_method in ('CASH', 'MOBILE_MONEY')),
  is_inventory_purchase boolean not null default false,
  notes text,
  created_at timestamptz not null default now()
);

create table if not exists public.stock_movements (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  branch_id uuid references public.branches(id),
  product_id uuid not null references public.products(id),
  movement_type text not null check (movement_type in ('OPENING','RESTOCK','SALE','DAMAGED','EXPIRED','SPILLED','SPOILED','ADJUSTMENT','RETURN','REVERSAL','TRANSFER_OUT','TRANSFER_IN')),
  quantity_change integer not null,
  reference_id text,
  reason text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.stock_transfers (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  from_branch_id uuid not null references public.branches(id),
  to_branch_id uuid not null references public.branches(id),
  idempotency_key text not null unique,
  status text not null default 'PENDING' check (status in ('PENDING','APPROVED','COMPLETED','CANCELLED')),
  requested_by_user_id uuid not null references auth.users(id),
  approved_by_user_id uuid references auth.users(id),
  notes text,
  created_at timestamptz not null default now(),
  completed_at timestamptz
);

create table if not exists public.audit_logs (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id),
  branch_id uuid references public.branches(id),
  user_id uuid not null references auth.users(id),
  action text not null,
  entity_type text not null,
  entity_id text not null,
  old_values jsonb,
  new_values jsonb,
  created_at timestamptz not null default now()
);

-- -----------------------------------------------------------------------------
-- Enable Row Level Security (RLS) on every shop table
-- -----------------------------------------------------------------------------
alter table public.shops enable row level security;
alter table public.branches enable row level security;
alter table public.branch_members enable row level security;
alter table public.products enable row level security;
alter table public.customers enable row level security;
alter table public.sales enable row level security;
alter table public.sale_items enable row level security;
alter table public.payments enable row level security;
alter table public.debt_payments enable row level security;
alter table public.expenses enable row level security;
alter table public.stock_movements enable row level security;
alter table public.stock_transfers enable row level security;
alter table public.audit_logs enable row level security;

-- Shops: strictly isolated to owner & active members
create policy shops_select on public.shops for select using (public.is_shop_member(id));
create policy shops_insert on public.shops for insert with check (owner_id = auth.uid());
create policy shops_update on public.shops for update using (owner_id = auth.uid());

-- Branches & staff management
create policy branches_select on public.branches for select using (public.is_shop_member(shop_id));
create policy branches_write on public.branches for all using (public.has_shop_role(shop_id, array['OWNER','ADMIN']));

create policy members_select on public.branch_members for select using (public.is_shop_member(shop_id));
create policy members_manage on public.branch_members for all using (public.has_shop_role(shop_id, array['OWNER','ADMIN']));

-- Products & stock
create policy products_select on public.products for select using (public.is_shop_member(shop_id));
create policy products_write on public.products for insert with check (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER','STOCK_CONTROLLER']));
create policy products_update on public.products for update using (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER','STOCK_CONTROLLER']));

-- Customers
create policy customers_select on public.customers for select using (public.is_shop_member(shop_id));
create policy customers_write on public.customers for insert with check (public.is_shop_member(shop_id));

-- Sales (append-only INSERT; status reversal allowed only for managers/owners; NO DELETE)
create policy sales_select on public.sales for select using (public.is_shop_member(shop_id));
create policy sales_insert on public.sales for insert with check (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER','CASHIER']));
create policy sales_reverse on public.sales for update using (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER']));

create policy sale_items_select on public.sale_items for select using (
  exists (select 1 from public.sales s where s.id = sale_id and public.is_shop_member(s.shop_id))
);
create policy sale_items_insert on public.sale_items for insert with check (
  exists (select 1 from public.sales s where s.id = sale_id and public.has_shop_role(s.shop_id, array['OWNER','ADMIN','BRANCH_MANAGER','CASHIER']))
);

-- Payments & Debt Payments (append-only: NO UPDATE, NO DELETE)
create policy payments_select on public.payments for select using (public.is_shop_member(shop_id));
create policy payments_insert on public.payments for insert with check (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER','CASHIER']));

create policy debt_payments_select on public.debt_payments for select using (public.is_shop_member(shop_id));
create policy debt_payments_insert on public.debt_payments for insert with check (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER','CASHIER']));

-- Expenses & stock movements (append-only)
create policy expenses_select on public.expenses for select using (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER']));
create policy expenses_insert on public.expenses for insert with check (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER']));

create policy stock_movements_select on public.stock_movements for select using (public.is_shop_member(shop_id));
create policy stock_movements_insert on public.stock_movements for insert with check (public.is_shop_member(shop_id));

-- Transfers: only managers/admins/owners can approve
create policy transfers_select on public.stock_transfers for select using (public.is_shop_member(shop_id));
create policy transfers_insert on public.stock_transfers for insert with check (public.is_shop_member(shop_id));
create policy transfers_approve on public.stock_transfers for update using (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER']));

-- Audit logs (STRICTLY immutable: SELECT for managers, INSERT for members, NO UPDATE/DELETE)
create policy audit_select on public.audit_logs for select using (public.has_shop_role(shop_id, array['OWNER','ADMIN','BRANCH_MANAGER']));
create policy audit_insert on public.audit_logs for insert with check (public.is_shop_member(shop_id));
