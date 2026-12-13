const mongoose = require('mongoose');

const CatalogMedicineSchema = new mongoose.Schema({
    brandName: { type: String, required: true, trim: true, index: true },
    genericName: { type: String, required: true, trim: true, index: true },
    strength: { type: String, default: '', trim: true },
    dosageForm: { type: String, default: '', trim: true },
    manufacturer: { type: String, default: '', trim: true },
    price: { type: String, default: '', trim: true },
    source: { type: String, default: 'Cloud Catalog', trim: true },
    updatedAt: { type: Date, default: Date.now },
});

CatalogMedicineSchema.index(
    { brandName: 1, genericName: 1, strength: 1, dosageForm: 1, manufacturer: 1 },
    { unique: true }
);

module.exports = mongoose.model('CatalogMedicine', CatalogMedicineSchema);
