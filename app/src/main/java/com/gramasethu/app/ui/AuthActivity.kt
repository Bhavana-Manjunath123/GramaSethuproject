package com.gramasethu.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.gramasethu.app.databinding.ActivityAuthBinding

class AuthActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAuthBinding
    private val auth by lazy { FirebaseAuth.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.loginButton.setOnClickListener { authenticate(register = false) }
        binding.registerButton.setOnClickListener { authenticate(register = true) }
        binding.forgotPasswordText.setOnClickListener { sendPasswordReset() }
    }

    private fun authenticate(register: Boolean) {
        val email = binding.emailInput.text?.toString()?.trim().orEmpty()
        val password = binding.passwordInput.text?.toString().orEmpty()

        if (email.isBlank() || password.length < 6) {
            toast("Enter a valid email and a password of at least 6 characters.")
            return
        }

        setLoading(true)
        val task = if (register) {
            auth.createUserWithEmailAndPassword(email, password)
        } else {
            auth.signInWithEmailAndPassword(email, password)
        }

        task.addOnSuccessListener {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }.addOnFailureListener {
            setLoading(false)
            toast(it.message ?: "Authentication failed.")
        }
    }

    private fun sendPasswordReset() {
        val email = binding.emailInput.text?.toString()?.trim().orEmpty()
        if (email.isBlank()) {
            toast("Enter your email first.")
            return
        }

        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener { toast("Password reset email sent.") }
            .addOnFailureListener { toast(it.message ?: "Could not send reset email.") }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        binding.loginButton.isEnabled = !loading
        binding.registerButton.isEnabled = !loading
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
