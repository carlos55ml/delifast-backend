-- Histórico global de pedidos de la administración (GET /admin/pedidos): filtra por
-- fechas y ordena por fecha sin elegir negocio. Los filtros por negocio ya usan
-- ix_pedidos_negocio_fecha (V1).
create index ix_pedidos_fecha on public.pedidos (fecha_creacion);
