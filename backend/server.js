require('dotenv').config();
const dns = require('dns');
const express = require('express');
const mongoose = require('mongoose');
const authRoutes = require('./routes/auth.routes');
const medicationRoutes = require('./routes/medication.routes');
const familyRoutes = require('./routes/family.routes');
const catalogRoutes = require('./routes/catalog.routes');

// Fallback to public IPv4 DNS if Node's c-ares resolver has only loopback DNS (breaks mongodb+srv lookups)
if (dns.getServers().every((server) => server === '127.0.0.1' || server === '::1')) {
    dns.setServers(['8.8.8.8', '1.1.1.1']);
}

const app = express();
const PORT = process.env.PORT || 5000;

app.use(express.json());

// Reuse MongoDB connection across serverless invocations
const cached = global._mongooseCache || (global._mongooseCache = { conn: null, promise: null });

async function connectDB() {
    if (cached.conn) return cached.conn;
    if (!cached.promise) {
        cached.promise = mongoose.connect(process.env.MONGO_URI)
            .then((m) => {
                console.log('MongoDB connected');
                return m;
            })
            .catch((err) => {
                cached.promise = null;
                throw err;
            });
    }
    cached.conn = await cached.promise;
    return cached.conn;
}

app.use(async (req, res, next) => {
    if (req.path === '/') return next();
    try {
        await connectDB();
        next();
    } catch (err) {
        console.error('MongoDB connection error:', err);
        res.status(500).json({ msg: 'Database connection failed' });
    }
});

// Routes
app.use('/api/auth', authRoutes);
app.use('/api/medications', medicationRoutes);
app.use('/api/family', familyRoutes);
app.use('/api/catalog', catalogRoutes);

app.get('/', (req, res) => {
    res.send('MedHelper Backend API');
});

// Start local HTTP server outside Vercel serverless runtime
if (!process.env.VERCEL) {
    connectDB().catch((err) => console.error('MongoDB connection error:', err));
    app.listen(PORT, () => {
        console.log(`Server running on port ${PORT}`);
    });
}

module.exports = app;
