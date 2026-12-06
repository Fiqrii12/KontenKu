package com.fiqrialwan.kontenku;

import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

public class DesignSystemActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_design_system);

        View dsRoot = findViewById(R.id.dsRoot);
        ViewCompat.setOnApplyWindowInsetsListener(dsRoot, (view, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
            );

            view.setPadding(
                    bars.left, bars.top, bars.right, bars.bottom
            );

            return insets;
        });

        MaterialButton btnDsBack = findViewById(R.id.btnDsBack);
        btnDsBack.setOnClickListener(view -> finish());
    }
}