package com.example.smartmotoristandcyclistsafetyapplication;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class ProfileFragment extends Fragment {

    private static final String DB_URL = "https://smart-motorist-cyclist-safety-default-rtdb.asia-southeast1.firebasedatabase.app/";
    private static final int PICK_IMAGE_REQ = 100;

    private ImageView profileImageView;
    private Button btnChangePhoto, btnUpdateProfile;
    private EditText edName, edEmail;

    private Uri selectedImageUri;
    private DatabaseReference profileRef;
    private FirebaseUser currentUser;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        profileImageView = view.findViewById(R.id.profile_image_view);
        btnChangePhoto = view.findViewById(R.id.btn_change_photo);
        btnUpdateProfile = view.findViewById(R.id.btn_update_profile);
        edName = view.findViewById(R.id.ed_name);
        edEmail = view.findViewById(R.id.ed_email);

        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(requireContext(), "No logged-in user found", Toast.LENGTH_SHORT).show();
            return view;
        }

        profileRef = FirebaseDatabase.getInstance(DB_URL)
                .getReference("users")
                .child(currentUser.getUid());

        btnChangePhoto.setOnClickListener(v -> pickImageFromGallery());
        btnUpdateProfile.setOnClickListener(v -> saveUserDataToFirebase());

        loadUserDataFromFirebase();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (currentUser == null) {
            currentUser = FirebaseAuth.getInstance().getCurrentUser();
        }
        if (currentUser != null) {
            loadUserDataFromFirebase();
        }
    }

    private void loadUserDataFromFirebase() {
        if (currentUser == null || profileRef == null) return;

        profileRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    if (currentUser.getEmail() != null) {
                        edEmail.setText(currentUser.getEmail());
                    }
                    return;
                }

                String name = snapshot.child("name").getValue(String.class);
                String email = snapshot.child("email").getValue(String.class);
                String imageUriStr = snapshot.child("imageUri").getValue(String.class);

                if (!TextUtils.isEmpty(name)) {
                    edName.setText(name);
                }

                if (!TextUtils.isEmpty(email)) {
                    edEmail.setText(email);
                } else if (currentUser.getEmail() != null) {
                    edEmail.setText(currentUser.getEmail());
                }

                if (!TextUtils.isEmpty(imageUriStr)) {
                    try {
                        selectedImageUri = Uri.parse(imageUriStr);
                        profileImageView.setImageURI(selectedImageUri);
                    } catch (Exception e) {
                        setPlaceholderImage();
                    }
                } else {
                    setPlaceholderImage();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(requireContext(),
                        "Failed to load profile: " + error.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void saveUserDataToFirebase() {
        if (currentUser == null || profileRef == null) {
            Toast.makeText(requireContext(), "No logged-in user found", Toast.LENGTH_SHORT).show();
            return;
        }

        String newName = edName.getText().toString().trim();
        String newEmail = edEmail.getText().toString().trim();

        if (newName.isEmpty()) {
            edName.setError("Name required");
            edName.requestFocus();
            return;
        }

        if (newEmail.isEmpty()) {
            edEmail.setError("Email required");
            edEmail.requestFocus();
            return;
        }

        UserProfile profile = new UserProfile(
                newName,
                newEmail,
                selectedImageUri != null ? selectedImageUri.toString() : ""
        );

        profileRef.setValue(profile)
                .addOnSuccessListener(aVoid -> {
                    if (!newEmail.equals(currentUser.getEmail())) {
                        currentUser.updateEmail(newEmail)
                                .addOnSuccessListener(unused ->
                                        Toast.makeText(requireContext(), "Profile updated!", Toast.LENGTH_SHORT).show()
                                )
                                .addOnFailureListener(e ->
                                        Toast.makeText(requireContext(),
                                                "Profile saved, but email update failed: " + e.getMessage(),
                                                Toast.LENGTH_LONG).show()
                                );
                    } else {
                        Toast.makeText(requireContext(), "Profile updated!", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(requireContext(),
                                "Failed to save: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show()
                );
    }

    private void setPlaceholderImage() {
        try {
            profileImageView.setImageResource(R.drawable.ic_profile_placeholder);
        } catch (Exception e) {
            profileImageView.setImageResource(android.R.drawable.ic_menu_myplaces);
        }
    }

    private void pickImageFromGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK,
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(intent, PICK_IMAGE_REQ);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_IMAGE_REQ
                && resultCode == Activity.RESULT_OK
                && data != null
                && data.getData() != null) {

            selectedImageUri = data.getData();
            profileImageView.setImageURI(selectedImageUri);
        }
    }
}