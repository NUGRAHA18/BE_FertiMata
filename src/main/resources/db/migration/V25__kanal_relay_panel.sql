-- Kanal relay panel 4-ch (alamat 20) mengikuti kabel yang terpasang (uji lapangan 24 Nov 2026):
-- K1/R0 = trolley jalan, K2/R1 = pan kamera, K3/R2 = arah trolley (koil MY4N #1), K4/R3 = pompa siram (SSR).
-- Rancangan awal: R0 pompa, R2 jalan, R3 arah. Kolom metadata hanya info untuk operator; pemetaan yang
-- dipakai ada di config edge agent (outputs.*.ch).
UPDATE actuator a
SET metadata   = COALESCE(a.metadata, '{}'::jsonb) || jsonb_build_object('channel', v.channel),
    updated_at = now()
FROM device d,
     (VALUES ('TROLLEY-RUN', 'R0'), ('TROLLEY-DIR', 'R2'), ('DIST-PUMP', 'R3')) AS v(code, channel)
WHERE a.device_id = d.id
  AND d.device_code = 'PANEL-01'
  AND a.code = v.code;
