-- V1.0 creó ruc como CHAR(11), que PostgreSQL almacena como bpchar (Types#CHAR).
-- Hibernate valida el atributo String como VARCHAR y no acepta ese tipo.
-- Esta migración alinea la columna con VARCHAR(11) sin borrar ni recrear la tabla:
-- conserva los datos, el UNIQUE y el CHECK existentes.
ALTER TABLE cliente_corporativo
    ALTER COLUMN ruc TYPE VARCHAR(11) USING ruc;
