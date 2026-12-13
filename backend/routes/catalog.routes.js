const express = require('express');
const router = express.Router();
const auth = require('../middleware/auth.middleware');
const {
    searchCatalog,
    listGenerics,
    getGenericBrands,
    upsertCustomMedicine,
} = require('../controllers/catalog.controller');

// @route   GET api/catalog/search?q=...
// @desc    Search generics & brands (Cloud MongoDB + DGDA BD dataset)
// @access  Public
router.get('/search', searchCatalog);

// @route   GET api/catalog/generics?q=...
// @desc    Browse or search generics index
// @access  Public
router.get('/generics', listGenerics);

// @route   GET api/catalog/generic?name=...
// @desc    Get generic monograph & all available brands for that generic
// @access  Public
router.get('/generic', getGenericBrands);

// @route   POST api/catalog/custom
// @desc    Add or update a newly released medicine in MongoDB catalog
// @access  Private
router.post('/custom', auth, upsertCustomMedicine);

module.exports = router;
