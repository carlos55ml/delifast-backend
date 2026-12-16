-- Pedidos creados por el negocio (RF-32, CU-07): pedidos por teléfono o en mostrador
-- sin cuenta de cliente. El negocio guarda el nombre del cliente; la dirección y el
-- teléfono ya eran copias en el pedido. Empiezan en EN_PREPARACION (los valida un empleado).

alter table public.pedidos
    alter column cliente_id drop not null,
    add column origen text not null default 'APP' check (origen in ('APP', 'NEGOCIO')),
    -- Gestor que lo creó (si luego se borra su perfil, el pedido se conserva).
    add column creado_por uuid references public.perfiles (id) on delete set null,
    add column nombre_cliente text;

-- APP: siempre con cliente y sin datos del negocio. NEGOCIO: sin cliente y con su nombre.
alter table public.pedidos
    add constraint ck_pedidos_origen check (
        (origen = 'APP' and cliente_id is not null and creado_por is null and nombre_cliente is null)
        or (origen = 'NEGOCIO' and cliente_id is null and nombre_cliente is not null)
    );

create index ix_pedidos_creado_por on public.pedidos (creado_por);

-- La política lectura_pedidos no cambia: con cliente_id nulo la primera condición es falsa,
-- y el negocio, su repartidor y el admin los siguen viendo por sus propias condiciones.
