-- Uji lapangan 27 Nov 2026 relay panel (alamat 20): CAMERA-PAN di R1 ternyata menjalankan trolley dan
-- TROLLEY-RUN di R2 memutar pan. Kabel sebenarnya: K2/R1 -> pin 9 KM1 (daya trolley), K3/R2 -> koil+ KM2 (pan).
-- Metadata hanya info untuk operator; pemetaan yang dipakai ada di config edge agent (outputs.*.ch).
UPDATE actuator a
SET metadata   = COALESCE(a.metadata, '{}'::jsonb) || jsonb_build_object('channel', v.channel),
    updated_at = now()
FROM device d,
     (VALUES ('TROLLEY-RUN', 'R1'), ('CAMERA-PAN', 'R2')) AS v(code, channel)
WHERE a.device_id = d.id
  AND d.device_code = 'PANEL-01'
  AND a.code = v.code;
