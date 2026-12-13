const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const User = require('../models/User');

exports.register = async (req, res) => {
    const { username, email, phoneNumber, password } = req.body;

    try {
        let user = await User.findOne({ $or: [{ email }, { username }, { phoneNumber }] });
        if (user) {
            return res.status(400).json({ msg: 'User with this email, username or phone number already exists' });
        }

        user = new User({
            username,
            email,
            phoneNumber,
            password
        });

        const salt = await bcrypt.genSalt(10);
        user.password = await bcrypt.hash(password, salt);

        await user.save();

        const payload = {
            user: {
                id: user.id
            }
        };

        jwt.sign(
            payload,
            process.env.JWT_SECRET,
            { expiresIn: '30d' },
            (err, token) => {
                if (err) throw err;
                res.json({ token });
            }
        );
    } catch (err) {
        console.error(err.message);
        res.status(500).send('Server error');
    }
};

exports.getProfile = async (req, res) => {
    try {
        const user = await User.findById(req.user.id).select('username email phoneNumber');
        if (!user) {
            return res.status(404).json({ msg: 'User not found' });
        }
        res.json({
            username: user.username,
            email: user.email,
            phoneNumber: user.phoneNumber
        });
    } catch (err) {
        console.error(err.message);
        res.status(500).send('Server error');
    }
};

exports.login = async (req, res) => {
    const { loginIdentifier, password } = req.body;

    try {
        let user = await User.findOne({ $or: [{ email: loginIdentifier }, { username: loginIdentifier }] });
        if (!user) {
            return res.status(400).json({ msg: 'Invalid Credentials' });
        }

        const isMatch = await bcrypt.compare(password, user.password);
        if (!isMatch) {
            return res.status(400).json({ msg: 'Invalid Credentials' });
        }

        const payload = {
            user: {
                id: user.id
            }
        };

        jwt.sign(
            payload,
            process.env.JWT_SECRET,
            { expiresIn: '30d' },
            (err, token) => {
                if (err) throw err;
                res.json({ token });
            }
        );
    } catch (err) {
        console.error(err.message);
        res.status(500).send('Server error');
    }
};

exports.getProfile = async (req, res) => {
    try {
        const user = await User.findById(req.user.id).select('username email phoneNumber');
        if (!user) {
            return res.status(404).json({ msg: 'User not found' });
        }
        res.json({
            username: user.username,
            email: user.email,
            phoneNumber: user.phoneNumber
        });
    } catch (err) {
        console.error(err.message);
        res.status(500).send('Server error');
    }
};
