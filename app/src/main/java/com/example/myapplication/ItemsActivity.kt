package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.app.DatePickerDialog
import android.widget.RadioButton
import android.widget.RadioGroup
import com.example.myapplication.Signinpage.Companion.validateInputs
import java.util.Calendar

class ItemsActivity : AppCompatActivity() {


    companion object {
        fun validateInputs(item_name: String, item_description: String, item_location: String, item_date: String, item_contact: String, item_found: Int): String? {
            if (item_name.isEmpty() || item_description.isEmpty() || item_location.isEmpty() || item_date.isEmpty() || item_contact.isEmpty()||item_found == -1) {
                return "Please fill all the fields"
            }
            return null
        }
    }
    private var photoPath: String = ""
    private val cameraLauncher =
        registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == RESULT_OK && photoPath.isNotEmpty()) {
                val bitmap = android.graphics.BitmapFactory.decodeFile(photoPath)
                if (bitmap != null) {
                    findViewById<ImageView>(R.id.imageView).setImageBitmap(bitmap)
                } else {
                    photoPath = ""
                    findViewById<ImageView>(R.id.imageView)
                        .setImageResource(R.drawable.ic_item_placeholder)
                }

            } else {
                photoPath = ""
                findViewById<ImageView>(R.id.imageView)
                    .setImageResource(R.drawable.ic_item_placeholder)
            }
        }

    private val galleryLauncher =
        registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.GetContent()
        ) { uri ->

            if (uri != null) {
                lifecycleScope.launch {
                    try {
                        val savedPhotoPath = withContext(Dispatchers.IO) {

                            val imageDirectory = java.io.File(filesDir, "item_images")
                            if (!imageDirectory.exists()) {
                                imageDirectory.mkdirs()
                            }

                            val imageFile = java.io.File.createTempFile(
                                "ITEM_",
                                ".jpg",
                                imageDirectory
                            )

                            contentResolver.openInputStream(uri).use { input ->
                                requireNotNull(input) { "Cannot open selected image" }

                                java.io.FileOutputStream(imageFile).use { output ->
                                    input.copyTo(output)
                                }
                            }

                            imageFile.absolutePath
                        }

                        photoPath = savedPhotoPath

                        findViewById<ImageView>(R.id.imageView)
                            .setImageURI(android.net.Uri.fromFile(java.io.File(savedPhotoPath)))

                    } catch (e: Exception) {
                        photoPath = ""
                        findViewById<ImageView>(R.id.imageView)
                            .setImageResource(R.drawable.ic_item_placeholder)

                        Toast.makeText(
                            this@ItemsActivity,
                            "Failed to load image: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_items)
        val sharedPreferences =
            getSharedPreferences("shared_per", MODE_PRIVATE)
        val userId = sharedPreferences.getInt("userId", -1)

       //val userId = intent.getIntExtra("userId", -1)

        if (userId == -1) {
            Toast.makeText(this, "Invalid user ID", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        val name = findViewById<EditText>(R.id.etname)
        val description = findViewById<EditText>(R.id.etdescription)
        val location = findViewById<EditText>(R.id.et_location)
        val date = findViewById<EditText>(R.id.et_date)
        val contact = findViewById<EditText>(R.id.et_number)
        val image = findViewById<ImageView>(R.id.imageView)
        image.setImageResource(R.drawable.ic_item_placeholder)
        val camera = findViewById<ImageButton>(R.id.imageButton)
        val gallery = findViewById<ImageButton>(R.id.gallery_btn)
        val save_button = findViewById<Button>(R.id.save_btn)
        val typeGroup = findViewById<RadioGroup>(R.id.item_type_group)
        val item_found=findViewById<RadioButton>(R.id.found_btn)
        val item_lost=findViewById<RadioButton>(R.id.lost_btn)
        var item_type="found"
        val item_db = AppDatabase.getInstance(this)
        val back=findViewById< ImageButton>(R.id.back_btn)
        date.setOnClickListener {
            val c = Calendar.getInstance()
            val dialog = DatePickerDialog(this, { _, year, month, day -> date.setText(String.format("%02d/%02d/%04d", day, month + 1, year))
                }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
            )
            dialog.datePicker.maxDate = System.currentTimeMillis()
            dialog.show()
        }
        camera.setOnClickListener {
            val dir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
            val file = java.io.File.createTempFile("IMG_", ".jpg", dir)
            photoPath = file.absolutePath

            val uri = androidx.core.content.FileProvider.getUriForFile(
                this, "${applicationContext.packageName}.fileprovider", file
            )
            val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
            }
            cameraLauncher.launch(cameraIntent)
        }
        gallery.setOnClickListener {
            galleryLauncher.launch("image/*")
        }

        save_button.setOnClickListener {
            val item_name = name.text.toString().trim()
            val item_description = description.text.toString().trim()
            val item_location = location.text.toString().trim()
            val item_date = date.text.toString().trim()
            val item_contact = contact.text.toString().trim()
            if(item_found.isChecked)
                item_type="found"
            else if(item_lost.isChecked)
                item_type="lost"

            val validationError = validateInputs(item_name, item_description,item_location,item_date,item_contact,typeGroup.checkedRadioButtonId)
            if (validationError != null) {
                Toast.makeText(this, validationError, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
             else {

                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) {

                            // Insert item and get its ID
                            val insertedItemId = item_db.itemDao().insertItem(
                                Items(
                                    name = item_name,
                                    description = item_description,
                                    photo = photoPath,
                                    date = item_date,
                                    location = item_location,
                                    contactInfo = item_contact,
                                    ownerUserId = userId,
                                    type = item_type
                                )
                            )

                            // Create notification linked to the inserted item
                            val notification = NotificationEntity(
                                userId = userId,
                                title = "Item Added Successfully",
                                message = "Your $item_type item '$item_name' has been added successfully.",
                                type = "ITEM_ADDED",
                                itemId = insertedItemId.toInt()
                            )

                            // Save notification
                            item_db.notificationDao().insertNotification(notification)
                        }

                        Toast.makeText(this@ItemsActivity, "Item saved successfully", Toast.LENGTH_SHORT).show()
                        name.text.clear()
                        description.text.clear()
                        location.text.clear()
                        date.text.clear()
                        contact.text.clear()
                        typeGroup.clearCheck()
                        photoPath = ""
                        image.setImageResource(R.drawable.ic_item_placeholder)
                    } catch (e: Exception) {
                        Toast.makeText(
                            this@ItemsActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        back.setOnClickListener { finish() }

    }}