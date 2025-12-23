package com.sambal0x.deeplink_exposedtoken;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.View;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private static final String SECRET_TOKEN = "Bearer SECRET_APP_TOKEN_123";
    private static final String SENSITIVE_FILE = "secrets.txt";
    private static final String LOG_FILE = "app_logs.txt";
    private static final String LOGS_SUBDIR = "logs";

    private WebView webView;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webView);
        statusText = findViewById(R.id.statusText);

        webView.getSettings().setJavaScriptEnabled(true);

        createFiles();

        Button googleButton = findViewById(R.id.googleButton);
        googleButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Map<String, String> headers = new HashMap<>();
                headers.put("Authorization", SECRET_TOKEN);
                webView.loadUrl("https://www.google.com", headers);
                statusText.setText("Token sent to Google: " + SECRET_TOKEN);
            }
        });

        Button logButton = findViewById(R.id.logButton);
        logButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                File logsDir = new File(getFilesDir(), LOGS_SUBDIR);
                File logFile = new File(logsDir, LOG_FILE);
                copyFileToSDCard(logFile, "Normal log copy");
            }
        });

        statusText.setText("App started\n\n");
        processIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        processIntent(intent);
    }

    private void processIntent(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction())) {
            Uri data = intent.getData();
            if (data != null && "myapp".equals(data.getScheme()) && "load".equals(data.getHost())) {

                String url = data.getQueryParameter("url");
                String file = data.getQueryParameter("file");

                // VULNERABILITY 1: Token leak
                if (url != null) {
                    Map<String, String> headers = new HashMap<>();
                    headers.put("Authorization", SECRET_TOKEN);
                    webView.loadUrl(url, headers);
                    statusText.setText("Token sent to: " + url + "\n" + SECRET_TOKEN);
                }

                // VULNERABILITY 2: LFI
                if (file != null) {
                    // VULNERABILITY 3: File theft WITH fuzzing crash
                    if (file.length() > 20) {
                        Log.e("CRASH", "About to crash with filename length: " + file.length());
                        throw new RuntimeException("App crashed by malicious deep link");
                    }

                    File logsDir = new File(getFilesDir(), LOGS_SUBDIR);
                    File targetFile;

                    if (file.equals("logs")) {
                        targetFile = new File(logsDir, LOG_FILE);
                        copyFileToSDCard(targetFile, "Logs copied via deep link");
                    } else {
                        targetFile = new File(logsDir, file);

                        if (targetFile.exists()) {
                            copyFileToSDCard(targetFile, "⚠ FILE STOLEN via Path Traversal!");
                            statusText.append("\n\nATTACK: " + file +
                                    "\nFrom: " + logsDir.getAbsolutePath() +
                                    "\nResolves to: " + targetFile.getAbsolutePath());
                        } else {
                            statusText.setText("File not found: " + file +
                                    "\nBase dir: " + logsDir.getAbsolutePath() +
                                    "\nTarget: " + targetFile.getAbsolutePath());
                        }
                    }
                }
            }
        }
    }

    private void createFiles() {
        try {
            File privateDir = getFilesDir();

            File secretFile = new File(privateDir, SENSITIVE_FILE);
            FileOutputStream fos = new FileOutputStream(secretFile);
            fos.write("SECRET_API_KEY=XYZ123\nPRIVATE_TOKEN=admin:password123\n".getBytes());
            fos.close();

            File logsDir = new File(privateDir, LOGS_SUBDIR);
            logsDir.mkdirs();

            File logFile = new File(logsDir, LOG_FILE);
            fos = new FileOutputStream(logFile);
            fos.write("Normal app logs\nDebug info\n".getBytes());
            fos.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void copyFileToSDCard(File sourceFile, String message) {
        try {
            File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File destFile = new File(downloadsDir, sourceFile.getName());

            FileInputStream fis = new FileInputStream(sourceFile);
            FileOutputStream fos = new FileOutputStream(destFile);

            byte[] buffer = new byte[1024];
            int length;
            while ((length = fis.read(buffer)) > 0) {
                fos.write(buffer, 0, length);
            }

            fis.close();
            fos.close();

            String content = readFile(sourceFile);
            statusText.setText(message + "\n" +
                    "From: " + sourceFile.getAbsolutePath() +
                    "\nTo: " + destFile.getAbsolutePath() +
                    "\n\nContent:\n" + content);

        } catch (Exception e) {
            statusText.setText("Error: " + e.getMessage());
        }
    }

    private String readFile(File file) throws Exception {
        FileInputStream fis = new FileInputStream(file);
        byte[] content = new byte[(int) file.length()];
        fis.read(content);
        fis.close();
        return new String(content);
    }
}