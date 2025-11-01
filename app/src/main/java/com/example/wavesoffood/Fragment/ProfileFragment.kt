package com.example.wavesoffood.Fragment

import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.example.wavesoffood.LoginActivity
import com.example.wavesoffood.databinding.FragmentProfilerBinding
import com.example.wavesoffood.model.UserModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

@Suppress("DEPRECATION")
class ProfileFragment : Fragment() {

    private lateinit var binding: FragmentProfilerBinding

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val database: FirebaseDatabase by lazy {
        FirebaseDatabase.getInstance(
            "https://waves-of-food-d1318-default-rtdb.asia-southeast1.firebasedatabase.app/"
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentProfilerBinding.inflate(inflater, container, false)

        // Load dữ liệu ban đầu
        setUserData()

        // Khoá edit mặc định
        setEditable(false)

        // Nút Edit: toggle cho phép chỉnh, NHƯNG email luôn khoá
        binding.btnEditProfile.setOnClickListener {
            val enable = !binding.edtName.isEnabled
            setEditable(enable)
        }

        //
        binding.btnLogout.setOnClickListener {
            // 1) Firebase sign out
            FirebaseAuth.getInstance().signOut()

            // 2) Google sign out (không cần default_web_client_id)
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .build()
            val googleClient = GoogleSignIn.getClient(requireContext(), gso)

            googleClient.signOut().addOnCompleteListener {
                startActivity(Intent(requireContext(), LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                requireActivity().finish()
            }
        }

        // Nút Save: chỉ cập nhật name/phone/address — KHÔNG cập nhật email
        binding.btnSaveInfo.setOnClickListener {
            val name = binding.edtName.text.toString().trim()
            val phone = binding.edtPhone.text.toString().trim()
            val address = binding.edtAddress.text.toString().trim()
            updateUserProfile(name, address, phone)
        }

        return binding.root
    }

    private fun setEditable(enable: Boolean) {
        binding.apply {
            edtName.isEnabled = enable
            edtPhone.isEnabled = enable
            edtAddress.isEnabled = enable
            // Email luôn bị khóa, không cho sửa
            edtEmail.isEnabled = false
        }
    }

    private fun updateUserProfile(name: String, address: String, phone: String) {
        val userId = auth.currentUser?.uid ?: run {
            Toast.makeText(requireContext(), "User not logged in", Toast.LENGTH_SHORT).show()
            return
        }

        val ref = database.getReference("users").child(userId)

        val updates = hashMapOf<String, Any?>(
            "name" to name.ifBlank { null },
            "address" to address.ifBlank { null },
            "phone" to phone.ifBlank { null }
        )

        setEditable(false)
        binding.btnSaveInfo.isEnabled = false

        ref.updateChildren(updates)
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Profile updated successfully", Toast.LENGTH_SHORT).show()
                setEditable(false)
                binding.btnSaveInfo.isEnabled = true
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Profile update failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                setEditable(true) // cho phép sửa lại nếu lỗi
                binding.btnSaveInfo.isEnabled = true
            }
    }

    private fun setUserData() {
        val userId = auth.currentUser?.uid ?: return
        val ref = database.getReference("users").child(userId)

        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!isAdded) return
                if (snapshot.exists()) {
                    val userProfile = snapshot.getValue(UserModel::class.java)
                    binding.edtName.setText(userProfile?.name ?: "")
                    binding.edtEmail.setText(userProfile?.email ?: "")
                    binding.edtAddress.setText(userProfile?.address ?: "")
                    binding.edtPhone.setText(userProfile?.phone ?: "")
                }
            }

            override fun onCancelled(error: DatabaseError) {
                if (!isAdded) return
                Toast.makeText(requireContext(), "Load profile failed: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    companion object
}
