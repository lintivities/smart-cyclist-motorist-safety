package com.example.smartmotoristandcyclistsafetyapplication;

import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

public class EmergencyContactsManager {

    private static final String TAG = "EmergencyContactsMgr";
    private static final String CONTACTS_NODE = "emergency_contacts";

    private static DatabaseReference baseRef(String userId) {
        return FirebaseDatabase.getInstance().getReference(CONTACTS_NODE).child(userId);
    }

    public static void addContact(String userId, String name, String phone, String email,
                                  Runnable onSuccess,
                                  java.util.function.Consumer<Exception> onFailure) {

        DatabaseReference ref = baseRef(userId).push();
        String id = ref.getKey();

        if (id == null) {
            Log.e(TAG, "Firebase push() returned null key");
            if (onFailure != null) onFailure.accept(new Exception("Failed to generate Firebase key"));
            return;
        }

        Contact c = new Contact(id, name, phone, email);

        Log.d(TAG, "Saving contact: name=" + name + " phone=" + phone + " email=" + email + " to path=" + ref.toString());

        ref.setValue(c)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Contact saved successfully: " + name);
                    if (onSuccess != null) onSuccess.run();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to save contact: " + e.getMessage(), e);
                    if (onFailure != null) onFailure.accept(e);
                });
    }

    public static void addContact(String userId, String name, String phone,
                                  Runnable onSuccess,
                                  java.util.function.Consumer<Exception> onFailure) {
        addContact(userId, name, phone, "", onSuccess, onFailure);
    }

    public static void removeContact(String userId, String contactId) {
        baseRef(userId).child(contactId).removeValue()
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Contact removed: " + contactId))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to remove contact: " + e.getMessage(), e));
    }

    public interface ContactsCallback {
        void onContactsLoaded(List<Contact> contacts);
    }
    public static void getContactsOnce(String userId, ContactsCallback callback) {
        Log.d(TAG, "Fetching contacts once from: " + baseRef(userId).toString());

        baseRef(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Contact> contacts = new ArrayList<>();
                Log.d(TAG, "Snapshot children count: " + snapshot.getChildrenCount());

                for (DataSnapshot ds : snapshot.getChildren()) {
                    Contact c = ds.getValue(Contact.class);
                    if (c != null) {
                        c.setId(ds.getKey());
                        contacts.add(c);
                        Log.d(TAG, "Loaded contact: " + c.getName() + " / " + c.getPhone() + " / " + c.getEmail());
                    }
                }
                callback.onContactsLoaded(contacts);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Firebase fetch cancelled: " + error.getMessage());
                callback.onContactsLoaded(new ArrayList<>());
            }
        });
    }
    public static void listenContacts(String userId, ContactsCallback callback) {
        Log.d(TAG, "Listening for contacts at: " + baseRef(userId).toString());

        baseRef(userId).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Contact> contacts = new ArrayList<>();
                Log.d(TAG, "Snapshot children count: " + snapshot.getChildrenCount());

                for (DataSnapshot ds : snapshot.getChildren()) {
                    Contact c = ds.getValue(Contact.class);
                    if (c != null) {
                        c.setId(ds.getKey());
                        contacts.add(c);
                        Log.d(TAG, "Loaded contact: " + c.getName() + " / " + c.getPhone());
                    }
                }
                callback.onContactsLoaded(contacts);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Firebase listen cancelled: " + error.getMessage());
                callback.onContactsLoaded(new ArrayList<>());
            }
        });
    }
}
