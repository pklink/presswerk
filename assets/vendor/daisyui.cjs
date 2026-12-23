module.exports = process.env.PRESSWERK_NPM_ASSETS
  ? require("daisyui").default
  : require("../../deps/daisyui/packages/bundle/daisyui")
