package com.example.smartmotoristandcyclistsafetyapplication;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.widget.ImageButton;

import java.util.ArrayList;

public class EmergencyContactsFragment extends Fragment {

    private static final String TAG = "EmergContactsFrag";

    private RecyclerView recyclerView;
    private ContactsAdapter adapter;
    private final ArrayList<Contact> contacts = new ArrayList<>();
    private Button fabAdd;
    private LinearLayout emptyState;

    private static final String USER_ID = "demoUser";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_emergency_contacts, container, false);

        recyclerView = view.findViewById(R.id.recyclerContacts);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));

        fabAdd = view.findViewById(R.id.fabAddContact);
        emptyState = view.findViewById(R.id.emptyState);

        adapter = new ContactsAdapter(contacts, contact -> {
            if (contact != null && contact.getId() != null) {
                EmergencyContactsManager.removeContact(USER_ID, contact.getId());
                Toast.makeText(requireContext(), "Contact deleted", Toast.LENGTH_SHORT).show();
            }
        });
        ImageButton btnBack = view.findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> getParentFragmentManager().popBackStack());

        recyclerView.setAdapter(adapter);

        fabAdd.setOnClickListener(v -> showAddContactDialog());

        loadContacts();

        return view;
    }

    private void updateEmptyState() {
        if (emptyState != null) {
            emptyState.setVisibility(contacts.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void loadContacts() {
        Log.d(TAG, "loadContacts() called for userId=" + USER_ID);

        EmergencyContactsManager.listenContacts(USER_ID, loaded -> {
            Log.d(TAG, "Contacts loaded: " + (loaded != null ? loaded.size() : 0));

            contacts.clear();
            if (loaded != null) contacts.addAll(loaded);
            adapter.notifyDataSetChanged();
            updateEmptyState();
        });
    }

    private void showAddContactDialog() {
        ContactDialog dialog = new ContactDialog(requireContext(), (name, phone, email) -> {

            Log.d(TAG, "Dialog callback: name=" + name + " phone=" + phone + " email=" + email);

            name = (name == null) ? "" : name.trim();
            phone = (phone == null) ? "" : phone.trim();
            email = (email == null) ? "" : email.trim();

            if (!name.isEmpty() && !phone.isEmpty()) {
                EmergencyContactsManager.addContact(
                        USER_ID,
                        name,
                        phone,
                        email,
                        () -> {
                            Log.d(TAG, "Contact saved to Firebase");
                            Toast.makeText(requireContext(), "Contact saved", Toast.LENGTH_SHORT).show();
                        },
                        e -> {
                            Log.e(TAG, "Save failed", e);
                            Toast.makeText(requireContext(), "Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                );
            } else {
                Toast.makeText(requireContext(), "Name and phone are required", Toast.LENGTH_SHORT).show();
            }
        });

        dialog.show();
    }
}
