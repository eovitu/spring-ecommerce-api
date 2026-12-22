DO $$
DECLARE
    duplicates TEXT;
BEGIN
    SELECT string_agg(normalized, ', ' ORDER BY normalized) INTO duplicates
    FROM (
        SELECT lower(btrim(name)) AS normalized
        FROM category
        WHERE name IS NOT NULL
        GROUP BY lower(btrim(name))
        HAVING count(*) > 1
    ) repeated;

    IF duplicates IS NOT NULL THEN
        RAISE EXCEPTION 'Categorias com nome repetido: %. Renomeie as repetidas e reinicie a aplicacao. Nenhum dado foi alterado.', duplicates;
    END IF;
END $$;

CREATE UNIQUE INDEX uk_category_name_normalized ON category (lower(btrim(name)));
