// © 2026 sstjepa. Sva prava zadržana.
// Same format as isValidUsername in app/.../util/Rules.kt
const USERNAME = /^[\p{L}\p{N}][\p{L}\p{N}_-]{2,19}$/u;

const isValidUsername = (username) => USERNAME.test(username);

/** "Pera" and "pera" are the same name. */
const usernameKey = (username) => username.toLowerCase();

const isCorrectAnswer = (expected, given) => expected.trim().toLowerCase() === given.trim().toLowerCase();

module.exports = { isValidUsername, usernameKey, isCorrectAnswer };
