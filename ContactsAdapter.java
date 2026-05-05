package com.example.smartmotoristandcyclistsafetyapplication;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

public class ContactsAdapter extends RecyclerView.Adapter<ContactsAdapter.ContactViewHolder> {

    private ArrayList<Contact> contacts;
    private OnContactDeleteListener deleteListener;

    public interface OnContactDeleteListener {
        void onDelete(Contact contact);
    }

    public ContactsAdapter(ArrayList<Contact> contacts, OnContactDeleteListener listener) {
        this.contacts = contacts;
        this.deleteListener = listener;
    }

    public void updateList(ArrayList<Contact> newContacts) {
        this.contacts.clear();
        this.contacts.addAll(newContacts);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ContactViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_contact, parent, false);
        return new ContactViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ContactViewHolder holder, int position) {
        Contact contact = contacts.get(position);
        holder.name.setText(contact.getName());
        holder.phone.setText(contact.getPhone());

        if (contact.getName() != null && !contact.getName().isEmpty()) {
            holder.initial.setText(String.valueOf(contact.getName().charAt(0)).toUpperCase());
        } else {
            holder.initial.setText("?");
        }

        if (contact.getEmail() != null && !contact.getEmail().isEmpty()) {
            holder.email.setText(contact.getEmail());
            holder.email.setVisibility(View.VISIBLE);
        } else {
            holder.email.setVisibility(View.GONE);
        }

        holder.btnDelete.setOnClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onDelete(contact);
            }
        });
    }

    @Override
    public int getItemCount() {
        return contacts.size();
    }

    static class ContactViewHolder extends RecyclerView.ViewHolder {
        TextView name, phone, email, initial;
        ImageButton btnDelete;

        public ContactViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tvContactName);
            phone = itemView.findViewById(R.id.tvContactPhone);
            email = itemView.findViewById(R.id.tvContactEmail);
            initial = itemView.findViewById(R.id.tvContactInitial);
            btnDelete = itemView.findViewById(R.id.btnDeleteContact);
        }
    }
}
