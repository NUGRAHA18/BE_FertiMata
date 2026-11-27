-- Kanal relay panel 4-ch (alamat 20) setelah kabel diperiksa ulang tim hardware (27 Nov 2026):
-- K1/R0 NO = SSR pompa siram, K2/R1 NO = koil+ KM2 (pan), K3/R2 NO = pin 9 KM1 (daya motor trolley),
-- K4/R3 NO = koil+ KM1 (arah trolley). Menggantikan peta V25; sama dengan rancangan awal.
-- Kolom metadata hanya info untuk operator; pemetaan yang dipakai ada di config edge agent (outputs.*.ch).
UPDATE actuator a
SET metadata   = COALESCE(a.metadata, '{}'::jsonb) || jsonb_build_object('channel', v.channel, 'load', v.load),
    updated_at = now()
FROM device d,
     (VALUES ('DIST-PUMP',   'R0', 'SSR-40DA -> Panasonic GP-129JXK-P2'),
             ('CAMERA-PAN',  'R1', 'koil+ KM2 (MY4N #2) -> motor JGY-370 12 V'),
             ('TROLLEY-RUN', 'R2', 'pin 9 KM1 (MY4N #1) -> motor trolley'),
             ('TROLLEY-DIR', 'R3', 'koil+ KM1 (MY4N #1)')) AS v(code, channel, load)
WHERE a.device_id = d.id
  AND d.device_code = 'PANEL-01'
  AND a.code = v.code;
