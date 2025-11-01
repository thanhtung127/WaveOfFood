@file:Suppress("DEPRECATION")

package com.example.wavesoffood

import android.app.Activity
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.example.wavesoffood.databinding.ActivityLoginBinding
import com.example.wavesoffood.model.UserModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.database

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var database: DatabaseReference
    private lateinit var googleSignInClient: GoogleSignInClient

    private val binding: ActivityLoginBinding by lazy {
        ActivityLoginBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        // Firebase
        auth = Firebase.auth
        database = Firebase
            .database("https://waves-of-food-d1318-default-rtdb.asia-southeast1.firebasedatabase.app/")
            .reference

        // Google Sign-In
        val googleSignInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, googleSignInOptions)

        // Nút Login (email/password)
        binding.btnLogin.setOnClickListener {
            val email = binding.edtEmailAddress.text.toString().trim()
            val password = binding.edtPassword.text.toString().trim()

            if (email.isBlank() || password.isBlank()) {
                Toast.makeText(this, "Please enter all the details", Toast.LENGTH_SHORT).show()
            } else {
                signInWithEmail(email, password)
            }
        }

        // Chuyển sang Signup
        binding.btnToSignup.setOnClickListener {
            startActivity(Intent(this, SignupActivity::class.java))
        }

        // Đăng nhập Google
        binding.btnGoogle.setOnClickListener {
            val signInIntent = googleSignInClient.signInIntent
            launcher.launch(signInIntent)
        }
    }

    // Google Sign-In result
    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            if (task.isSuccessful) {
                val account: GoogleSignInAccount? = task.result
                val credential = GoogleAuthProvider.getCredential(account?.idToken, null)
                auth.signInWithCredential(credential).addOnCompleteListener { signTask ->
                    if (signTask.isSuccessful) {
                        // Lưu hồ sơ nếu lần đầu đăng nhập Google
                        saveUserDataFromGoogleIfNew()
                        Toast.makeText(this, "Sign in Successfully", Toast.LENGTH_SHORT).show()
                        goToMain()
                    } else {
                        Toast.makeText(
                            this,
                            signTask.exception?.localizedMessage ?: "Sign in failed",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } else {
                Toast.makeText(this, "Sign in failed", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Sign in failed", Toast.LENGTH_SHORT).show()
        }
    }

    // Đăng nhập bằng email/password
    private fun signInWithEmail(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    if (user?.isEmailVerified == true) {
                        goToMain()
                    } else {
                        Toast.makeText(this, "Please verify your email before logging in.", Toast.LENGTH_LONG).show()
                        // Đảm bảo không giữ phiên chưa verify
                        auth.signOut()
                    }
                } else {
                    Toast.makeText(
                        this,
                        task.exception?.localizedMessage ?: "Login failed",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
    }

    // Tự động điều hướng nếu đã đăng nhập hợp lệ
    override fun onStart() {
        super.onStart()
        val currentUser = auth.currentUser
        if (currentUser != null) {
            if (isGoogleUser(currentUser) || currentUser.isEmailVerified) {
                goToMain()
            } else {
                // Nếu là email/password nhưng chưa verify thì signOut để quay lại màn Login
                auth.signOut()
            }
        }
    }

    private fun isGoogleUser(user: FirebaseUser): Boolean {
        return user.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }
    }

    // Lưu hồ sơ từ Google nếu lần đầu đăng nhập
    private fun saveUserDataFromGoogleIfNew() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        database.child("users").child(uid).get()
            .addOnSuccessListener { snap ->
                if (!snap.exists()) {
                    val cu = auth.currentUser
                    val user = UserModel(
                        name = cu?.displayName,
                        email = cu?.email,
                        phone = null,
                        address = null
                    )
                    database.child("users").child(uid).setValue(user)
                }
            }
    }

    // Điều hướng vào Main và xóa toàn bộ back stack
    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}
