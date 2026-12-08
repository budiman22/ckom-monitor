package id.ckom.monitor;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

/** Layar Pengaturan: alamat server + cadangan + password + Simpan & Uji Koneksi + tema. */
public class SettingsActivity extends Activity {

    private EditText etUrl, etFallbackUrl, etPassword;
    private TextView tvTestResult;
    private RadioGroup rgTheme;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        etUrl = findViewById(R.id.etUrl);
        etFallbackUrl = findViewById(R.id.etFallbackUrl);
        etPassword = findViewById(R.id.etPassword);
        tvTestResult = findViewById(R.id.tvTestResult);

        etUrl.setText(Prefs.getUrl(this));
        etFallbackUrl.setText(Prefs.getFallbackUrl(this));
        etPassword.setText(Prefs.getPassword(this));

        // Pilihan tema: langsung disimpan saat dipilih; layar utama
        // memuat ulang (recreate) saat pengguna kembali.
        rgTheme = findViewById(R.id.rgTheme);
        int theme = Prefs.getTheme(this);
        int checkedId = theme == Prefs.THEME_LIGHT ? R.id.rbThemeLight
                : theme == Prefs.THEME_DASHBOARD ? R.id.rbThemeDashboard
                : R.id.rbThemeDark;
        ((RadioButton) findViewById(checkedId)).setChecked(true);
        rgTheme.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                int t = checkedId == R.id.rbThemeLight ? Prefs.THEME_LIGHT
                        : checkedId == R.id.rbThemeDashboard ? Prefs.THEME_DASHBOARD
                        : Prefs.THEME_DARK;
                Prefs.saveTheme(SettingsActivity.this, t);
                // Widget langsung ikut berubah (v1.4): render ulang dari cache.
                WidgetUpdater.applyThemeNow(SettingsActivity.this);
                Toast.makeText(SettingsActivity.this,
                        R.string.msg_theme_saved, Toast.LENGTH_SHORT).show();
            }
        });

        Button btnSave = findViewById(R.id.btnSave);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });

        Button btnTest = findViewById(R.id.btnTest);
        btnTest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                testConnection();
            }
        });

        Button btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    private void save() {
        String url = etUrl.getText().toString().trim();
        String fallbackUrl = etFallbackUrl.getText().toString().trim();
        String pass = etPassword.getText().toString();
        if (url.isEmpty()) {
            Toast.makeText(this, R.string.msg_fill_first, Toast.LENGTH_SHORT).show();
            return;
        }
        Prefs.saveSettings(this, url, fallbackUrl, pass);
        Toast.makeText(this, R.string.msg_saved, Toast.LENGTH_SHORT).show();
    }

    private void testConnection() {
        final String url = etUrl.getText().toString().trim();
        final String fallbackUrl = etFallbackUrl.getText().toString().trim();
        final String pass = etPassword.getText().toString();
        if (url.isEmpty() || pass.isEmpty()) {
            tvTestResult.setText(R.string.msg_fill_first);
            return;
        }
        tvTestResult.setText(R.string.msg_loading);
        final String token = Prefs.getToken(this);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final ApiClient.StatusResult r =
                            ApiClient.getStatus(url, fallbackUrl, pass, token);
                    if (r.token != null && !r.token.equals(token)) {
                        Prefs.saveToken(SettingsActivity.this, r.token);
                    }
                    final String msg = getString(R.string.msg_test_ok,
                            FormatUtil.pct(r.data.cpuPct),
                            FormatUtil.pct(r.data.memPct()),
                            r.usedBaseUrl);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvTestResult.setText(msg);
                        }
                    });
                } catch (final ApiClient.ApiException e) {
                    final String detail;
                    if (e.kind == 1) {
                        detail = getString(R.string.err_auth);
                    } else if (e.kind == 2) {
                        detail = getString(R.string.err_server, e.getMessage());
                    } else {
                        detail = getString(R.string.err_offline);
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvTestResult.setText(getString(R.string.msg_test_fail, detail));
                        }
                    });
                }
            }
        }).start();
    }
}
