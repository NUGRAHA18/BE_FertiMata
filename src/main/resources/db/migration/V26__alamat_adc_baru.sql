-- Modul ADC 7-ch pengganti (R4AVA07, dipasang 27 Nov 2026) dipakai di alamat bawaan pabrik 1, bukan 10.
-- Modul lama di alamat 10 rusak (tidak memancarkan apa pun di bus). Kolom metadata/deskripsi hanya info
-- untuk operator; alamat yang dipakai ada di config edge agent (devices.adc.address).
-- Catatan: sensor tanah 7-in-1 juga bawaan alamat 1, jadi alamatnya harus diganti sebelum dipasang.
UPDATE sensor s
SET metadata   = COALESCE(s.metadata, '{}'::jsonb) || jsonb_build_object('modbusAddress', '1'),
    updated_at = now()
FROM device d
WHERE s.device_id = d.id
  AND d.device_code = 'RIO-TANK-01'
  AND s.code IN ('TANK-EC', 'TANK-PH');

UPDATE device
SET description = replace(description, 'ADC 7-ch alamat 10', 'ADC 7-ch alamat 1'),
    metadata    = COALESCE(metadata, '{}'::jsonb) || '{"modbusAddress": "1, 6, 21"}'::jsonb,
    updated_at  = now()
WHERE device_code = 'RIO-TANK-01';
