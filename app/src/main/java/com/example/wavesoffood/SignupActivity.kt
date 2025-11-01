@file:Suppress("DEPRECATION")

package com.example.wavesoffood

import android.app.Activity
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.example.wavesoffood.databinding.ActivitySignupBinding
import com.example.wavesoffood.model.UserModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.database

class SignupActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var database: DatabaseReference
    private lateinit var googleSignInClient: GoogleSignInClient

    private val binding: ActivitySignupBinding by lazy {
        ActivitySignupBinding.inflate(layoutInflater)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        val googleSignInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id)).requestEmail().build()

        //initialize Firebase Auth
        auth = Firebase.auth
        //initialize Firebase database
        database = Firebase.database("https://waves-of-food-d1318-default-rtdb.asia-southeast1.firebasedatabase.app/").reference
        //initialize of Google
        googleSignInClient = GoogleSignIn.getClient(this,googleSignInOptions)

        //Code btnCreateAccount
        binding.btnCreateAccount.setOnClickListener {
            val name = binding.edtUserName.text.toString().trim()
            val email = binding.edtEmailOrPhone.text.toString().trim()
            val password = binding.edtPassword.text.toString().trim()

            if (name.isBlank() || email.isBlank() || password.isBlank()) {
                Toast.makeText(this, "Please fill all details", Toast.LENGTH_SHORT).show()
            } else {
                createAccount(name, email, password)
            }
        }

        //Code btnToLogin
        binding.btnToLogin.setOnClickListener {
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
        }

        //Code btnGoogle
        binding.btnGoogle.setOnClickListener {
            val signIntent = googleSignInClient.signInIntent
            launcher.launch(signIntent)
        }
    }

    //Xử lý đăng nhập Google
    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            if (task.isSuccessful) {
                val account: GoogleSignInAccount? = task.result
                val credential = GoogleAuthProvider.getCredential(account?.idToken, null)
                auth.signInWithCredential(credential).addOnCompleteListener { signTask ->
                    if (signTask.isSuccessful) {
                        // Lưu hồ sơ nếu lần đầu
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

    //Tạo tài khoản mới
    private fun createAccount(name: String, email: String, password: String) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    // Gửi email xác minh
                    auth.currentUser?.sendEmailVerification()

                    // Lưu hồ sơ user (name, email, phone, address)
                    saveUserData(name = name, email = email)

                    Toast.makeText(
                        this,
                        "Account created. Please verify your email before logging in.",
                        Toast.LENGTH_LONG
                    ).show()

                    // Điều hướng về Login và xoá back stack
                    startActivity(Intent(this, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                    finish()
                } else {
                    Toast.makeText(
                        this,
                        task.exception?.localizedMessage ?: "Account Creation Failed",
                        Toast.LENGTH_SHORT
                    ).show()
                    Log.d("Account", "createAccount: Failure", task.exception)
                }
            }
    }

    //Lưu thông tin người dùng vào Firebase Realtime Database

    private fun saveUserData(
        name: String?,
        email: String?,
        phone: String? = null,
        address: String? = null
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val user = UserModel(
            name = name?.ifBlank { null },
            email = email?.ifBlank { null },
            phone = phone?.ifBlank { null },
            address = address?.ifBlank { null }
        )
        database.child("users").child(uid).setValue(user)
    }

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

    // Điều hướng vào Main và xóa toàn bộ back stack để không back về Signup/Login
    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}