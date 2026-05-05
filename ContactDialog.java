package com.example.smartmotoristandcyclistsafetyapplication;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;

import androidx.annotation.NonNull;

public class ContactDialog extends Dialog {

    public interface OnContactSaveListener {
        void onSave(String name, String phone, String email);
    }

    private final OnContactSaveListener listener;

    private EditText edName;
    private EditText edPhone;
    private EditText edEmail;
    private Button btnCancel;
    private Button btnSave;
    private ImageButton btnClose;

    public ContactDialog(@NonNull Context context, OnContactSaveListener listener) {
        super(context);
        this.listener = listener;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_add_contact);
        setCancelable(true);

        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        edName = findViewById(R.id.edContactName);
        edPhone = findViewById(R.id.edContactPhone);
        edEmail = findViewById(R.id.edContactEmail);
        btnCancel = findViewById(R.id.btnCancelContact);
        btnSave = findViewById(R.id.btnSaveContact);
        btnClose = findViewById(R.id.btnCloseDialog);

        btnClose.setOnClickListener(v -> dismiss());
        btnCancel.setOnClickListener(v -> dismiss());
        btnSave.setOnClickListener(v -> saveContact());
    }

    private void saveContact() {
        String name = edName.getText().toString().trim();
        String phone = edPhone.getText().toString().trim();
        String email = edEmail.getText().toString().trim();

        boolean hasError = false;

        if (TextUtils.isEmpty(name)) {
            edName.setError("Name is required");
            hasError = true;
        }

        if (TextUtils.isEmpty(phone)) {
            edPhone.setError("Phone number is required");
            hasError = true;
        }

        if (!TextUtils.isEmpty(email)
                && !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            edEmail.setError("Enter a valid email");
            hasError = true;
        }

        if (hasError) {
            return;
        }

        if (listener != null) {
            listener.onSave(name, phone, email);
        }
        dismiss();
    }
}