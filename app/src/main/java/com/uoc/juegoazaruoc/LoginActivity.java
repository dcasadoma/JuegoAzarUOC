package com.uoc.juegoazaruoc;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

public class LoginActivity extends AppCompatActivity {

    private FirebaseAuth firebaseAuth;
    private GoogleSignInClient googleSignInClient;
    private Button btnGoogleSignIn;
    private ProgressBar pbLoginLoading;
    private TextView tvLoginStatus;

    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                try {
                    GoogleSignInAccount account = task.getResult(ApiException.class);
                    if (account != null && account.getIdToken() != null) {
                        autenticarEnFirebaseConGoogle(account.getIdToken());
                    } else {
                        mostrarCarga(false, "");
                        Toast.makeText(this, getString(R.string.login_error, "ID Token nulo"), Toast.LENGTH_LONG).show();
                    }
                } catch (ApiException e) {
                    mostrarCarga(false, "");
                    Toast.makeText(this, getString(R.string.login_error, "Código " + e.getStatusCode()), Toast.LENGTH_LONG).show();
                }
            }
    );

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        firebaseAuth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser != null) {
            irAPantallaPrincipal();
            return;
        }

        setContentView(R.layout.activity_login);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.title_login));
        }

        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn);
        pbLoginLoading = findViewById(R.id.pbLoginLoading);
        tvLoginStatus = findViewById(R.id.tvLoginStatus);

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        btnGoogleSignIn.setOnClickListener(v -> {
            mostrarCarga(true, getString(R.string.login_loading));
            Intent signInIntent = googleSignInClient.getSignInIntent();
            googleSignInLauncher.launch(signInIntent);
        });
    }

    private void autenticarEnFirebaseConGoogle(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        firebaseAuth.signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = firebaseAuth.getCurrentUser();
                        String nombre = (user != null && user.getDisplayName() != null)
                                ? user.getDisplayName()
                                : "Jugador";
                        Toast.makeText(this, getString(R.string.login_success, nombre), Toast.LENGTH_SHORT).show();
                        irAPantallaPrincipal();
                    } else {
                        mostrarCarga(false, "");
                        String err = (task.getException() != null) ? task.getException().getMessage() : "Error Firebase";
                        Toast.makeText(this, getString(R.string.login_error, err), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void mostrarCarga(boolean cargando, String mensaje) {
        btnGoogleSignIn.setEnabled(!cargando);
        pbLoginLoading.setVisibility(cargando ? View.VISIBLE : View.GONE);
        tvLoginStatus.setText(mensaje);
    }

    private void irAPantallaPrincipal() {
        MusicState.setMusicEnabled(true);
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}