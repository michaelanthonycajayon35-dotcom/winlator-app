package com.winlator;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.container.Drive;

import java.io.File;
import java.util.ArrayList;

public class SampFragment extends Fragment {
    private static final String PREF_PATH = "samp_path";
    private static final String PREF_NICK = "samp_nick";
    private static final String PREF_SERVER = "samp_server";
    private static final String PREF_PROFILE = "samp_profile";
    private static final String DEFAULT_PATH = "D:\\GTA San Andreas\\samp.exe";
    private static final String[] PROFILE_SCREEN_SIZES = {"800x450", "1280x720", "1920x1080"};

    private EditText etPath;
    private EditText etNick;
    private EditText etServer;
    private Spinner spProfile;
    private SharedPreferences preferences;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.samp_fragment, container, false);
        preferences = PreferenceManager.getDefaultSharedPreferences(requireContext());

        etPath = view.findViewById(R.id.ETSampPath);
        etNick = view.findViewById(R.id.ETSampNick);
        etServer = view.findViewById(R.id.ETSampServer);
        spProfile = view.findViewById(R.id.SSampProfile);

        etPath.setText(preferences.getString(PREF_PATH, DEFAULT_PATH));
        etNick.setText(preferences.getString(PREF_NICK, "Player"));
        etServer.setText(preferences.getString(PREF_SERVER, ""));

        String[] profileNames = new String[]{
            getString(R.string.samp_profile_low),
            getString(R.string.samp_profile_medium),
            getString(R.string.samp_profile_high)
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, profileNames);
        spProfile.setAdapter(adapter);
        int savedProfile = preferences.getInt(PREF_PROFILE, 1);
        if (savedProfile < 0 || savedProfile >= PROFILE_SCREEN_SIZES.length) savedProfile = 1;
        spProfile.setSelection(savedProfile);

        view.findViewById(R.id.BTSampPlay).setOnClickListener((v) -> play());
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ((AppCompatActivity)requireActivity()).getSupportActionBar().setTitle(R.string.samp_play);
    }

    private void play() {
        String path = etPath.getText().toString().trim();
        String nick = etNick.getText().toString().trim().replace(" ", "_");
        String server = etServer.getText().toString().trim();
        int profile = spProfile.getSelectedItemPosition();
        if (profile < 0 || profile >= PROFILE_SCREEN_SIZES.length) profile = 1;

        preferences.edit()
            .putString(PREF_PATH, path)
            .putString(PREF_NICK, nick)
            .putString(PREF_SERVER, server)
            .putInt(PREF_PROFILE, profile)
            .apply();

        ContainerManager manager = new ContainerManager(requireContext());
        ArrayList<Container> containers = manager.getContainers();
        if (containers.isEmpty()) {
            Toast.makeText(requireContext(), R.string.samp_no_container, Toast.LENGTH_LONG).show();
            return;
        }

        Container container = containers.get(0);
        String unixPath = toUnixPath(container, path);
        if (unixPath == null || !(new File(unixPath)).isFile()) {
            Toast.makeText(requireContext(), R.string.samp_not_found, Toast.LENGTH_LONG).show();
            return;
        }

        container.setScreenSize(PROFILE_SCREEN_SIZES[profile]);
        container.saveData();

        StringBuilder execPath = new StringBuilder(unixPath);
        if (!server.isEmpty()) {
            String host = server;
            String port = "7777";
            int colonIndex = server.lastIndexOf(':');
            if (colonIndex > 0) {
                host = server.substring(0, colonIndex);
                port = server.substring(colonIndex + 1);
            }
            execPath.append(" -c");
            if (!nick.isEmpty()) execPath.append(" -n ").append(nick);
            execPath.append(" -h ").append(host).append(" -p ").append(port);
        }

        Intent intent = new Intent(requireActivity(), XServerDisplayActivity.class);
        intent.putExtra("container_id", container.id);
        intent.putExtra("exec_path", execPath.toString());
        requireActivity().startActivity(intent);
    }

    private String toUnixPath(Container container, String path) {
        if (path.isEmpty()) return null;

        if (path.length() > 2 && path.charAt(1) == ':') {
            String letter = path.substring(0, 1).toUpperCase();
            String rest = path.substring(2).replace("\\", "/");
            if (!rest.startsWith("/")) rest = "/" + rest;

            for (Drive drive : container.drivesIterator()) {
                if (drive.letter.equalsIgnoreCase(letter)) {
                    String base = drive.path;
                    if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
                    return base + rest;
                }
            }
            return null;
        }

        return path.startsWith("/") ? path : null;
    }
}
