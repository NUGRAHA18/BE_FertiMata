package com.fertimata.backend.alert;

/** Konstanta, bukan enum: kolomnya teks bebas dan alat boleh mengirim tipe baru. */
public final class AlertType {

    /** Device terdaftar berhenti melapor melewati batas waktu. */
    public static final String DEVICE_OFFLINE = "DEVICE_OFFLINE";

    /** Device yang offline melapor lagi. */
    public static final String DEVICE_RECOVERED = "DEVICE_RECOVERED";

    /** Perintah tidak terkirim atau alat melaporkan gagal. */
    public static final String ACTUATOR_COMMAND_FAILED = "ACTUATOR_COMMAND_FAILED";

    /** Pesan telemetri tidak bisa diproses sepenuhnya. */
    public static final String TELEMETRY_REJECTED = "TELEMETRY_REJECTED";

    /** Sumber daya yang dilaporkan bukan pasokan normal (mis. BATTERY). */
    public static final String POWER_BACKUP = "POWER_BACKUP";

    /** Daya kembali normal setelah memakai cadangan. */
    public static final String POWER_RESTORED = "POWER_RESTORED";

    /** Jadwal siram tidak jalan: ditolak aturan keselamatan atau pompa tidak tersedia. */
    public static final String IRRIGATION_SKIPPED = "IRRIGATION_SKIPPED";

    /** Pemupukan jatuh tempo tidak menuang apa pun (data basi, AI tidak bisa dipakai, perintah ditolak). */
    public static final String FERTILIZATION_SKIPPED = "FERTILIZATION_SKIPPED";

    /** Pemupukan berhenti di tengah; sebagian pompa sempat menuang. */
    public static final String FERTILIZATION_PARTIAL = "FERTILIZATION_PARTIAL";

    /** Mode siram AI gagal pada satu sesi; memakai lama isian jadwal (INFO). */
    public static final String IRRIGATION_AI_FALLBACK = "IRRIGATION_AI_FALLBACK";

    /** Pupuk tertunda beberapa hari berturut-turut karena AI menilai tidak perlu siram (INFO). */
    public static final String FERTILIZATION_POSTPONED = "FERTILIZATION_POSTPONED";

    /** Sensor dalam daftar uji drift sudah lama tidak dicek dengan larutan standar. */
    public static final String DRIFT_CHECK_DUE = "DRIFT_CHECK_DUE";

    /** Kalibrasi debit pompa dosing belum ada atau kedaluwarsa. */
    public static final String PUMP_CALIBRATION_DUE = "PUMP_CALIBRATION_DUE";

    /** Cadangan untuk alert alat tanpa tipe. Tipe dari alat (mis. {@code SSR_SHORT}) disimpan apa adanya. */
    public static final String DEVICE_REPORTED = "DEVICE_REPORTED";

    private AlertType() {}
}
