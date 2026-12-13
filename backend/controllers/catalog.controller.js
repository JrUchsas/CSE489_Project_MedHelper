const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const mongoose = require('mongoose');
const CatalogMedicine = require('../models/CatalogMedicine');

let cachedCatalog = null;

function loadCatalog() {
    if (cachedCatalog) return cachedCatalog;
    const gzPath = path.join(__dirname, '..', 'data', 'bd_catalog.json.gz');
    const raw = zlib.gunzipSync(fs.readFileSync(gzPath)).toString('utf8');
    cachedCatalog = JSON.parse(raw);
    return cachedCatalog;
}

function escapeRegex(str) {
    return str.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function mapMongoDoc(doc) {
    return {
        b: doc.brandName,
        g: doc.genericName,
        s: doc.strength || '',
        d: doc.dosageForm || '',
        m: doc.manufacturer || '',
        p: doc.price || '',
        src: doc.source || 'Cloud Catalog',
    };
}

function scoreMatch(text, qLower) {
    const lower = (text || '').toLowerCase();
    if (lower === qLower) return 0;
    if (lower.startsWith(qLower)) return 1;
    if (lower.includes(qLower)) return 2;
    return 99;
}

exports.searchCatalog = async (req, res) => {
    try {
        const q = (req.query.q || '').toString().trim();
        const limit = Math.min(Math.max(parseInt(req.query.limit, 10) || 25, 1), 60);
        const catalog = loadCatalog();

        if (!q || q.length < 2) {
            return res.json({
                version: catalog.version,
                generics: catalog.generics.slice(0, 12),
                brands: [],
            });
        }

        const qLower = q.toLowerCase();
        const regex = new RegExp(escapeRegex(q), 'i');

        // 1. Check MongoDB for newly released / updated medicines first
        let mongoDocs = [];
        if (mongoose.connection.readyState === 1) {
            try {
                mongoDocs = await CatalogMedicine.find({
                    $or: [{ brandName: regex }, { genericName: regex }],
                })
                    .sort({ updatedAt: -1 })
                    .limit(limit)
                    .lean();
            } catch (err) {
                console.warn('Mongo catalog query skipped:', err.message);
            }
        }

        // 2. Match generics in bundled DGDA+MIT catalog + any new generics from MongoDB
        const genMap = new Map();
        for (const g of catalog.generics) {
            if (g.n.toLowerCase().includes(qLower)) {
                genMap.set(g.n.toLowerCase(), { ...g, _score: scoreMatch(g.n, qLower) });
            }
        }
        for (const doc of mongoDocs) {
            const gKey = (doc.genericName || '').toLowerCase();
            if (!gKey) continue;
            if (!genMap.has(gKey) && gKey.includes(qLower)) {
                genMap.set(gKey, {
                    n: doc.genericName,
                    c: 1,
                    _score: scoreMatch(doc.genericName, qLower),
                });
            }
        }
        const matchedGenerics = Array.from(genMap.values())
            .sort((a, b) => a._score - b._score || b.c - a.c || a.n.localeCompare(b.n))
            .slice(0, 12)
            .map(({ _score, ...rest }) => rest);

        // 3. Match brands (MongoDB newer releases first, then DGDA dataset)
        const brandResults = [];
        const seenKeys = new Set();

        for (const doc of mongoDocs) {
            const item = mapMongoDoc(doc);
            const key = `${item.b}|${item.g}|${item.s}|${item.d}|${item.m}`.toLowerCase();
            if (!seenKeys.has(key)) {
                seenKeys.add(key);
                brandResults.push(item);
            }
        }

        const catalogMatches = [];
        for (const item of catalog.brands) {
            const bScore = scoreMatch(item.b, qLower);
            const gScore = scoreMatch(item.g, qLower);
            let best = Math.min(bScore, gScore + 3);
            if (best < 99) {
                if ((item.s || '').includes('100 %') || (item.d || '').toLowerCase().includes('powder for')) {
                    best += 2;
                }
                if (item.p) best -= 0.2;
                catalogMatches.push({ item, best });
            }
        }
        catalogMatches.sort(
            (a, z) =>
                a.best - z.best ||
                a.item.b.localeCompare(z.item.b) ||
                a.item.s.localeCompare(z.item.s)
        );

        for (const { item } of catalogMatches) {
            if (brandResults.length >= limit) break;
            const key = `${item.b}|${item.g}|${item.s}|${item.d}|${item.m}`.toLowerCase();
            if (!seenKeys.has(key)) {
                seenKeys.add(key);
                brandResults.push({ ...item, p: item.p || '', src: 'DGDA BD' });
            }
        }

        // Also surface generics belonging to top matched brands (e.g. searching "Napa" surfaces "Paracetamol")
        for (const item of brandResults) {
            const gLower = (item.g || '').toLowerCase();
            if (!gLower || genMap.has(gLower)) continue;
            const foundGen = catalog.generics.find((g) => g.n.toLowerCase() === gLower);
            if (foundGen) {
                genMap.set(gLower, { ...foundGen, _score: 10 });
            } else {
                genMap.set(gLower, { n: item.g, c: 1, _score: 15 });
            }
        }
        const finalGenerics = Array.from(genMap.values())
            .sort((a, b) => a._score - b._score || b.c - a.c || a.n.localeCompare(b.n))
            .slice(0, 12)
            .map(({ _score, ...rest }) => rest);

        return res.json({
            version: catalog.version,
            generics: finalGenerics,
            brands: brandResults.slice(0, limit),
        });
    } catch (err) {
        console.error('Catalog search error:', err);
        res.status(500).json({ msg: 'Catalog search failed' });
    }
};

exports.listGenerics = async (req, res) => {
    try {
        const q = (req.query.q || '').toString().trim().toLowerCase();
        const limit = Math.min(Math.max(parseInt(req.query.limit, 10) || 30, 1), 100);
        const catalog = loadCatalog();

        let items = catalog.generics;
        if (q) {
            items = items
                .filter((g) => g.n.toLowerCase().includes(q))
                .sort((a, b) => scoreMatch(a.n, q) - scoreMatch(b.n, q) || b.c - a.c);
        }

        return res.json({
            version: catalog.version,
            totalGenerics: catalog.totalGenerics,
            generics: items.slice(0, limit),
        });
    } catch (err) {
        console.error('List generics error:', err);
        res.status(500).json({ msg: 'Failed to list generics' });
    }
};

exports.getGenericBrands = async (req, res) => {
    try {
        const name = (req.query.name || '').toString().trim();
        if (!name) return res.status(400).json({ msg: 'Generic name is required' });

        const limit = Math.min(Math.max(parseInt(req.query.limit, 10) || 200, 1), 500);
        const catalog = loadCatalog();
        const targetLower = name.toLowerCase();

        const genericMeta =
            catalog.generics.find((g) => g.n.toLowerCase() === targetLower) ||
            catalog.generics.find((g) => g.n.toLowerCase().includes(targetLower)) || {
                n: name,
                c: 0,
            };

        const exactNameLower = genericMeta.n.toLowerCase();
        let mongoDocs = [];
        if (mongoose.connection.readyState === 1) {
            try {
                mongoDocs = await CatalogMedicine.find({
                    genericName: new RegExp(`^${escapeRegex(genericMeta.n)}$`, 'i'),
                })
                    .sort({ brandName: 1 })
                    .lean();
            } catch (err) {
                console.warn('Mongo generic brands query skipped:', err.message);
            }
        }

        const results = [];
        const seen = new Set();
        for (const doc of mongoDocs) {
            const item = mapMongoDoc(doc);
            const key = `${item.b}|${item.g}|${item.s}|${item.d}|${item.m}`.toLowerCase();
            if (!seen.has(key)) {
                seen.add(key);
                results.push(item);
            }
        }

        for (const item of catalog.brands) {
            if (item.g.toLowerCase() === exactNameLower) {
                const key = `${item.b}|${item.g}|${item.s}|${item.d}|${item.m}`.toLowerCase();
                if (!seen.has(key)) {
                    seen.add(key);
                    results.push({ ...item, p: item.p || '', src: 'DGDA BD' });
                }
            }
        }

        return res.json({
            version: catalog.version,
            generic: { ...genericMeta, c: Math.max(genericMeta.c || 0, results.length) },
            totalBrands: results.length,
            brands: results.slice(0, limit),
        });
    } catch (err) {
        console.error('Get generic brands error:', err);
        res.status(500).json({ msg: 'Failed to load generic brands' });
    }
};

exports.upsertCustomMedicine = async (req, res) => {
    try {
        const { brandName, genericName, strength = '', dosageForm = '', manufacturer = '', price = '' } = req.body || {};
        if (!brandName || !genericName) {
            return res.status(400).json({ msg: 'brandName and genericName are required' });
        }

        const updated = await CatalogMedicine.findOneAndUpdate(
            {
                brandName: brandName.trim(),
                genericName: genericName.trim(),
                strength: strength.trim(),
                dosageForm: dosageForm.trim(),
                manufacturer: manufacturer.trim(),
            },
            {
                $set: {
                    price: price.trim(),
                    source: 'Cloud Catalog',
                    updatedAt: new Date(),
                },
            },
            { new: true, upsert: true }
        );

        res.status(201).json(mapMongoDoc(updated));
    } catch (err) {
        console.error('Upsert custom medicine error:', err);
        res.status(500).json({ msg: 'Failed to save catalog medicine' });
    }
};
